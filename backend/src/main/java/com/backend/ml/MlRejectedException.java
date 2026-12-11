package com.backend.ml;

import org.springframework.http.HttpStatus;

import java.util.Set;

/**
 * Le service ML a refusé la requête (réponse 4xx).
 *
 * <p>Deux cas très différents :
 * <ul>
 *   <li><b>erreur de l'utilisateur</b> (format non supporté, fichier trop gros, PDF scanné) :
 *       le message est affichable tel quel ;</li>
 *   <li><b>bug de contrat</b> (validation Pydantic, route introuvable...) : c'est une erreur
 *       de notre côté, à ne pas exposer à l'utilisateur.</li>
 * </ul>
 */
public class MlRejectedException extends MlServiceException {

    /** Codes d'erreur ML dus à l'entrée de l'utilisateur (voir ml-service/app/errors.py). */
    private static final Set<String> USER_ERROR_CODES =
            Set.of("UNSUPPORTED_FORMAT", "FILE_TOO_LARGE", "EMPTY_DOCUMENT");

    /** Statut et code tels que renvoyés par le service ML (≠ ceux renvoyés à notre client). */
    private final int mlStatus;
    private final String mlCode;

    public MlRejectedException(int mlStatus, String mlCode, String detail) {
        super(clientStatus(mlStatus, mlCode),
                isUserError(mlCode) ? mlCode : "ML_CONTRACT_ERROR",
                isUserError(mlCode) ? "Document refusé" : "Erreur du service d'analyse",
                // Refus inattendu = désaccord de contrat backend/ML (notre bug) : détail dans les logs seulement
                isUserError(mlCode) ? detail : "Le service d'analyse a rencontré une erreur interne.",
                "Requête rejetée par le service ML (HTTP " + mlStatus + ", " + mlCode + ") : " + detail, null);
        this.mlStatus = mlStatus;
        this.mlCode = mlCode;
    }

    public int getMlStatus() {
        return mlStatus;
    }

    public String getMlCode() {
        return mlCode;
    }

    public boolean isUserError() {
        return isUserError(mlCode);
    }

    private static boolean isUserError(String code) {
        return USER_ERROR_CODES.contains(code);
    }

    private static HttpStatus clientStatus(int mlStatus, String mlCode) {
        return isUserError(mlCode) ? HttpStatus.valueOf(mlStatus) : HttpStatus.BAD_GATEWAY;
    }
}
