package com.backend.common.exception;

public class AlreadyAppliedException extends ConflictException {
    public AlreadyAppliedException() {
        super("ALREADY_APPLIED", "Déjà postulé", "Vous avez déjà postulé à cette offre.");
    }
}
