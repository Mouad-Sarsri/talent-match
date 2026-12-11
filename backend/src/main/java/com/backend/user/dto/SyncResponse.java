package com.backend.user.dto;

/**
 * @param created              true si le profil vient d'être créé (HTTP 201), false s'il existait déjà (200)
 * @param tokenRefreshRequired true si le token présenté ne contient pas encore le rôle du compte
 *                             (attribué à l'instant dans Keycloak) : le frontend doit alors renouveler son
 *                             token (keycloak.updateToken(-1)) avant d'appeler les routes réservées à un rôle
 */
public record SyncResponse(UserResponse user, boolean created, boolean tokenRefreshRequired) {}
