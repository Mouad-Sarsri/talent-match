package com.backend.user.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.common.exception.AccountSyncException;
import com.backend.common.exception.UserNotSyncedException;
import com.backend.security.KeycloakRoles;
import com.backend.security.RealmRoleAssigner;
import com.backend.user.dto.SyncResponse;
import com.backend.user.dto.UserResponse;
import com.backend.user.entity.Role;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

/**
 * Lien entre l'identité Keycloak et le profil métier.
 *
 * <p>Sans {@code @Transactional} : l'appel à Keycloak se fait hors transaction, les écritures
 * passent par {@link UserPersistence}.
 *
 * <p>Première connexion ({@code POST /api/auth/sync}) :
 * <ol>
 *   <li>profil déjà présent : rien à créer, on rafraîchit e-mail/nom (idempotent) ;</li>
 *   <li>sinon le rôle est déterminé : rôle déjà présent dans le token (attribué par un administrateur ou
 *       par l'approbation d'une demande recruteur), sinon CANDIDATE. L'inscription ne permet pas de choisir
 *       son rôle ;</li>
 *   <li>si le token n'a pas ce rôle, il est attribué dans Keycloak AVANT de créer le profil :
 *       si la base échoue ensuite, le prochain appel retrouvera un token cohérent et réessaiera ;</li>
 *   <li>le profil est créé ; {@code tokenRefreshRequired} signale au frontend de renouveler son token.</li>
 * </ol>
 *
 * <p>Sécurité : aucun champ saisi par l'utilisateur ne détermine son rôle. Un recruteur est un candidat dont
 * une demande a été approuvée par un administrateur (feature recruiterrequest).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    private final UserPersistence persistence;
    private final RealmRoleAssigner roleAssigner;

    public SyncResponse sync(Jwt jwt) {
        UUID userId = userId(jwt);
        Set<String> tokenRoles = KeycloakRoles.realmRoles(jwt);
        String email = jwt.getClaimAsString("email");
        String firstName = jwt.getClaimAsString("given_name");
        String lastName = jwt.getClaimAsString("family_name");

        Optional<UserResponse> existing = persistence.findAndRefresh(userId, email, firstName, lastName);
        if (existing.isPresent()) {
            UserResponse user = existing.get();
            return new SyncResponse(user, false, !tokenRoles.contains(user.role().name()));
        }

        if (email == null || email.isBlank()) {
            throw new AccountSyncException(
                    "Adresse e-mail absente du compte : autorisez le partage de l'e-mail auprès du fournisseur de connexion.");
        }
        Role role = resolveRole(jwt, tokenRoles);
        boolean roleAlreadyInToken = tokenRoles.contains(role.name());
        if (!roleAlreadyInToken) {
            roleAssigner.assignRealmRole(userId, role.name());
            log.info("Rôle {} attribué dans Keycloak à l'utilisateur {}", role, userId);
        }

        try {
            UserResponse created = persistence.create(userId, email, firstName, lastName, role);
            return new SyncResponse(created, true, !roleAlreadyInToken);
        } catch (DataIntegrityViolationException e) {
            // Deux /sync simultanés (ex. double initialisation d'Angular) : l'autre a gagné, on renvoie son résultat.
            // Si le profil n'existe toujours pas, c'est une autre violation (e-mail déjà pris) : on la remonte.
            UserResponse existingNow = persistence.find(userId).orElseThrow(() -> e);
            return new SyncResponse(existingNow, false, !roleAlreadyInToken);
        }
    }

    public UserResponse me(Jwt jwt) {
        return persistence.find(userId(jwt)).orElseThrow(UserNotSyncedException::new);
    }

    private static Role resolveRole(Jwt jwt, Set<String> tokenRoles) {
        boolean candidate = tokenRoles.contains(Role.CANDIDATE.name());
        boolean recruiter = tokenRoles.contains(Role.RECRUITER.name());
        if (candidate && recruiter) {
            throw new AccountSyncException(
                    "Le compte possède à la fois les rôles CANDIDATE et RECRUITER : un seul est autorisé. Contactez l'administrateur.");
        }
        if (candidate) {
            return Role.CANDIDATE;
        }
        if (recruiter) {
            return Role.RECRUITER;
        }
        if (tokenRoles.contains(Role.ADMIN.name())) {
            // Le rôle ADMIN ne vient que d'une attribution manuelle dans Keycloak (token signé) : jamais du claim account_type
            return Role.ADMIN;
        }
        // tout nouveau compte est candidat ; un ancien attribut account_type éventuel est ignoré
        return Role.CANDIDATE;
    }

    private static UUID userId(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AccountSyncException("Identifiant utilisateur invalide dans le token.");
        }
    }
}
