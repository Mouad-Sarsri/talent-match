package com.backend.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Racine de toutes les erreurs que l'API traduit en réponse HTTP.
 *
 * <p>Chaque exception porte ce qu'il faut pour construire la réponse : statut, code stable pour le
 * frontend, titre court et {@code detail} (message affichable à l'utilisateur). Le
 * {@link GlobalExceptionHandler} est le seul endroit qui fait cette traduction.
 *
 * <p>{@link #getMessage()} peut différer de {@link #getDetail()} : pour une erreur technique (ML ou
 * Keycloak en panne) le message contient le détail pour les logs, jamais renvoyé au client.
 */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String title;
    /** Texte destiné au client. */
    private final String detail;

    /** Cas courant : le message est affichable tel quel. */
    protected ApiException(HttpStatus status, String code, String title, String message) {
        this(status, code, title, message, message, null);
    }

    /** Erreur technique : {@code detail} pour le client, {@code internalMessage} et {@code cause} pour les logs. */
    protected ApiException(HttpStatus status, String code, String title, String detail,
                           String internalMessage, Throwable cause) {
        super(internalMessage, cause);
        this.status = status;
        this.code = code;
        this.title = title;
        this.detail = detail;
    }
}
