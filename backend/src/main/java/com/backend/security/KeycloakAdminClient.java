package com.backend.security;

import lombok.RequiredArgsConstructor;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Component;

/**
 * Actions d'administration sur Keycloak, via la bibliothèque {@code keycloak-admin-client} et le compte de service
 * du client {@code talent-match-backend} (rôles realm-management {@code manage-users}, {@code view-users},
 * {@code view-realm}, déjà dans realm-export.json). La bibliothèque gère le token (obtention, renouvellement).
 *
 * <p>Deux usages, deux interfaces : {@link RealmRoleAssigner} (attribution automatique à l'inscription,
 * ADMIN interdit) et {@link IdentityAdmin} (actions explicites d'un administrateur).
 *
 * <p>Les exceptions de la bibliothèque (JAX-RS) ne sortent jamais de cette classe : elles deviennent une
 * {@link KeycloakAdminException} (503 côté API) ou, pour un compte inexistant, une
 * {@link IdentityUserNotFoundException} (404). Les autres features ne dépendent pas de JAX-RS.
 */
@Component
@RequiredArgsConstructor
class KeycloakAdminClient implements RealmRoleAssigner, IdentityAdmin {

    /** Attribuables automatiquement à l'inscription. ADMIN est volontairement absent. */
    private static final Set<String> ASSIGNABLE_ROLES = Set.of("CANDIDATE", "RECRUITER");
    /** Rôles qu'un administrateur peut attribuer ou retirer explicitement. */
    private static final Set<String> BUSINESS_ROLES = Set.of("CANDIDATE", "RECRUITER", "ADMIN");

    private final RealmAccess access;

    // ------------------------------------------------------------ RealmRoleAssigner

    @Override
    public void assignRealmRole(UUID userId, String roleName) {
        if (!ASSIGNABLE_ROLES.contains(roleName)) {
            throw new IllegalArgumentException("Rôle non attribuable automatiquement : " + roleName);
        }
        call("Attribution du rôle " + roleName, userId, () -> {
            RoleRepresentation role = lookupRole(roleName);
            user(userId).roles().realmLevel().add(List.of(role));
            return null;
        });
    }

    // ------------------------------------------------------------ IdentityAdmin

    @Override
    public IdentityUser getUser(UUID userId) {
        return call("Lecture du compte", userId, () -> toIdentityUser(userId, user(userId).toRepresentation()));
    }

    @Override
    public void setEnabled(UUID userId, boolean enabled) {
        call("Changement d'état du compte", userId, () -> {
            UserResource resource = user(userId);
            UserRepresentation representation = resource.toRepresentation();
            representation.setEnabled(enabled);
            resource.update(representation); // représentation complète relue juste avant : rien d'autre n'est perdu
            return null;
        });
    }

    @Override
    public void logout(UUID userId) {
        call("Fermeture des sessions", userId, () -> {
            user(userId).logout();
            return null;
        });
    }

    @Override
    public void sendPasswordResetEmail(UUID userId) {
        call("Envoi de l'e-mail de réinitialisation", userId, () -> {
            user(userId).executeActionsEmail(List.of("UPDATE_PASSWORD"));
            return null;
        });
    }

    @Override
    public void updateNames(UUID userId, String firstName, String lastName) {
        call("Mise à jour du profil", userId, () -> {
            UserResource resource = user(userId);
            UserRepresentation representation = resource.toRepresentation();
            representation.setFirstName(firstName);
            representation.setLastName(lastName);
            resource.update(representation);
            return null;
        });
    }

    @Override
    public Set<String> businessRoles(UUID userId) {
        return call("Lecture des rôles", userId, () -> user(userId).roles().realmLevel().listAll().stream()
                .map(RoleRepresentation::getName)
                .filter(BUSINESS_ROLES::contains)
                .collect(Collectors.toUnmodifiableSet()));
    }

    @Override
    public void addRealmRole(UUID userId, String roleName) {
        requireBusinessRole(roleName);
        call("Attribution du rôle " + roleName, userId, () -> {
            RoleRepresentation role = lookupRole(roleName);
            user(userId).roles().realmLevel().add(List.of(role));
            return null;
        });
    }

    @Override
    public void removeRealmRole(UUID userId, String roleName) {
        requireBusinessRole(roleName);
        call("Retrait du rôle " + roleName, userId, () -> {
            RoleRepresentation role = lookupRole(roleName);
            user(userId).roles().realmLevel().remove(List.of(role));
            return null;
        });
    }

    // ------------------------------------------------------------ interne

    private static void requireBusinessRole(String roleName) {
        if (!BUSINESS_ROLES.contains(roleName)) {
            throw new IllegalArgumentException("Rôle inconnu : " + roleName);
        }
    }

    private UserResource user(UUID userId) {
        return access.realm().users().get(userId.toString());
    }

    /** Un rôle absent du realm est une erreur de configuration, pas un « compte introuvable ». */
    private RoleRepresentation lookupRole(String roleName) {
        try {
            return access.realm().roles().get(roleName).toRepresentation();
        } catch (NotFoundException missing) {
            throw new KeycloakAdminException("Rôle introuvable dans le realm : " + roleName);
        }
    }

    /**
     * Exécute un appel à la bibliothèque et traduit ses exceptions : 404 sur un appel ciblant un compte
     * ({@code userId} non nul) = compte introuvable ; toute autre erreur HTTP ou réseau = {@link KeycloakAdminException}.
     */
    private <T> T call(String action, UUID userId, Supplier<T> call) {
        try {
            return call.get();
        } catch (WebApplicationException e) {
            int status = e.getResponse() == null ? 0 : e.getResponse().getStatus();
            if (userId != null && status == 404) {
                throw new IdentityUserNotFoundException(userId);
            }
            throw new KeycloakAdminException(action + " impossible (HTTP " + status + ")", e);
        } catch (ProcessingException e) {
            throw new KeycloakAdminException(action + " impossible : Keycloak injoignable", e);
        }
    }

    private static IdentityUser toIdentityUser(UUID userId, UserRepresentation user) {
        return new IdentityUser(
                userId,
                user.getEmail(),
                Boolean.TRUE.equals(user.isEmailVerified()),
                !Boolean.FALSE.equals(user.isEnabled()), // absent = activé, comme dans Keycloak
                user.getFirstName(),
                user.getLastName());
    }
}
