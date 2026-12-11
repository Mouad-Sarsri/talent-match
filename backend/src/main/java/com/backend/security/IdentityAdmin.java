package com.backend.security;

import java.util.Set;
import java.util.UUID;

/**
 * Opérations d'administration des comptes sur Keycloak. Interface : permet de les simuler dans les tests et
 * garde les autres features indépendantes de l'API REST de Keycloak.
 *
 * <p>Contrairement à {@link RealmRoleAssigner} (attribution automatique à l'inscription, ADMIN interdit),
 * ces méthodes servent aux actions explicites d'un administrateur authentifié : elles acceptent les trois
 * rôles métier. L'appelant est responsable de vérifier que l'acteur est ADMIN et de journaliser l'action.
 *
 * @throws IdentityUserNotFoundException si le compte n'existe pas
 * @throws KeycloakAdminException        si Keycloak est injoignable ou refuse l'opération
 */
public interface IdentityAdmin {

    IdentityUser getUser(UUID userId);

    /** Active ou désactive le compte (un compte désactivé ne peut plus se connecter). */
    void setEnabled(UUID userId, boolean enabled);

    /** Ferme toutes les sessions du compte : les refresh tokens cessent de fonctionner. */
    void logout(UUID userId);

    /** Envoie l'e-mail « mettre à jour le mot de passe » (nécessite le SMTP du realm). */
    void sendPasswordResetEmail(UUID userId);

    /** Met à jour prénom et nom dans Keycloak ; les autres attributs du compte sont conservés. */
    void updateNames(UUID userId, String firstName, String lastName);

    /** Rôles du realm portés par le compte, restreints aux rôles métier (CANDIDATE, RECRUITER, ADMIN). */
    Set<String> businessRoles(UUID userId);

    void addRealmRole(UUID userId, String roleName);

    void removeRealmRole(UUID userId, String roleName);
}
