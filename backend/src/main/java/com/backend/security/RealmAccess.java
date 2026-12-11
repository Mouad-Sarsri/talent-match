package com.backend.security;

import org.keycloak.admin.client.resource.RealmResource;

/** Accès à la ressource « realm » de la bibliothèque keycloak-admin-client. Interface : simulable dans les tests. */
interface RealmAccess {

    /** @throws KeycloakAdminException si le secret du client n'est pas configuré */
    RealmResource realm();
}
