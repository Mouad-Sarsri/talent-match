package com.backend.user.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.common.exception.AccountException;
import com.backend.common.exception.UserNotSyncedException;
import com.backend.security.IdentityAdmin;
import com.backend.security.IdentityUser;
import com.backend.security.KeycloakAdminException;
import com.backend.user.dto.UserResponse;
import com.backend.user.entity.Role;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Gestion des comptes : état, rôle, mot de passe, profil. Keycloak est la source de vérité de l'identité ; la
 * base locale en garde un miroir (état et rôle) pour les droits métier et pour bloquer immédiatement un compte
 * désactivé. API publique de la feature user, utilisée par admin et recruiterrequest.
 *
 * <p>Sans {@code @Transactional} : les appels à Keycloak se font hors transaction, les écritures locales passent
 * par {@link UserPersistence}. Chaque opération est rejouable : si elle échoue à mi-chemin, l'administrateur la
 * relance et l'état converge.
 *
 * <p>L'acteur et la règle « pas sur soi-même » sont gérés par l'appelant (feature admin) ; ce service ne sait
 * pas qui agit.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AccountService {

    private final IdentityAdmin identity;
    private final UserPersistence persistence;
    private final AccountStatusProviderImpl status;

    /**
     * Désactiver : l'état local est changé EN PREMIER (les tokens déjà émis sont refusés tout de suite), puis
     * Keycloak, puis les sessions sont fermées. Activer : Keycloak d'abord. Dans les deux cas, l'état le plus
     * restrictif est appliqué en premier.
     */
    public void setEnabled(UUID userId, boolean enabled) {
        identity.getUser(userId); // 404 avant tout changement si le compte n'existe pas
        if (!enabled) {
            persistence.setEnabled(userId, false);
            status.evict(userId);
            identity.setEnabled(userId, false);
            try {
                identity.logout(userId);
            } catch (KeycloakAdminException e) {
                // non bloquant : le compte désactivé ne peut plus se reconnecter ni renouveler son token
                log.warn("Compte {} désactivé mais fermeture des sessions impossible : {}", userId, e.getMessage());
            }
        } else {
            identity.setEnabled(userId, true);
            persistence.setEnabled(userId, true);
            status.evict(userId);
        }
    }

    /**
     * Donne au compte UN SEUL rôle métier : le nouveau rôle est ajouté d'abord (jamais de fenêtre sans rôle), les
     * autres rôles métier sont retirés, puis le profil local suit. Si le compte n'a jamais été synchronisé, seul
     * Keycloak change : son premier /sync reprendra le rôle du token.
     */
    public void changeRole(UUID userId, Role newRole) {
        Set<String> current = identity.businessRoles(userId);
        if (!current.contains(newRole.name())) {
            identity.addRealmRole(userId, newRole.name());
        }
        for (String role : current) {
            if (!role.equals(newRole.name())) {
                identity.removeRealmRole(userId, role);
            }
        }
        persistence.changeRole(userId, newRole);
    }

    public void sendPasswordReset(UUID userId) {
        IdentityUser user = identity.getUser(userId);
        if (user.email() == null || user.email().isBlank()) {
            throw new AccountException(HttpStatus.BAD_REQUEST, "NO_EMAIL", "Ce compte n'a pas d'adresse e-mail.");
        }
        if (!user.enabled()) {
            throw new AccountException(HttpStatus.CONFLICT, "ACCOUNT_DISABLED", "Le compte est désactivé.");
        }
        identity.sendPasswordResetEmail(userId);
    }

    /** Profil de l'utilisateur lui-même : prénom et nom, dans Keycloak puis en base. */
    public UserResponse updateProfile(UUID userId, String firstName, String lastName) {
        persistence.find(userId).orElseThrow(UserNotSyncedException::new); // refuse avant de toucher Keycloak
        String first = firstName.strip();
        String last = lastName.strip();
        identity.updateNames(userId, first, last);
        return persistence.updateNames(userId, first, last).orElseThrow(UserNotSyncedException::new);
    }
}
