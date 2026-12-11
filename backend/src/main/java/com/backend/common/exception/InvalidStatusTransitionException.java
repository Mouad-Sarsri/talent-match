package com.backend.common.exception;

import org.springframework.http.HttpStatus;

import java.util.Collection;

/** Transition de statut interdite ; indépendante du type de statut (la feature fournit libellés et suites permises). */
public class InvalidStatusTransitionException extends ApiException {
    public InvalidStatusTransitionException(Object from, Object to, Collection<?> allowedNext) {
        super(HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION", "Changement de statut impossible",
                "Passage de " + from + " à " + to + " impossible. Statuts autorisés : "
                        + (allowedNext.isEmpty() ? "aucun (statut définitif)" : allowedNext));
    }
}
