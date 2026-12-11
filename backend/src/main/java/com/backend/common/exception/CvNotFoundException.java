package com.backend.common.exception;

public class CvNotFoundException extends ResourceNotFoundException {
    public CvNotFoundException() {
        super("CV_NOT_FOUND", "CV introuvable", "Aucun CV trouvé pour ce candidat.");
    }
}
