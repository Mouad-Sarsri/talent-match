package com.backend.cv.entity;

public enum ParsingStatus {
    /** Fichier reçu et stocké, analyse en attente (service ML indisponible) : relancée automatiquement. */
    PENDING,
    /** Analyse terminée : le CV est exploitable pour le matching. */
    DONE,
    /** Analyse abandonnée (trop d'échecs ou erreur définitive) : le candidat doit déposer un nouveau CV. */
    FAILED
}
