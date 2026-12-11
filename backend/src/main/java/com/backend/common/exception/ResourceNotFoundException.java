package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Ressource introuvable (404). Utilisable telle quelle pour un cas simple
 * ({@code new ResourceNotFoundException("Utilisateur", id)}), ou comme parent d'une exception
 * dédiée quand le frontend a besoin d'un {@code code} précis ({@link OfferNotFoundException}...).
 */
public class ResourceNotFoundException extends ApiException {

    public static final String CODE = "RESOURCE_NOT_FOUND";

    public ResourceNotFoundException(String resource, Object identifier) {
        this(CODE, resource + " introuvable", resource + " introuvable : " + identifier);
    }

    /** Pour les sous-classes : code et textes propres à la ressource. */
    protected ResourceNotFoundException(String code, String title, String message) {
        super(HttpStatus.NOT_FOUND, code, title, message);
    }
}
