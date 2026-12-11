package com.backend.common.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Point unique de traduction des exceptions en {@code ProblemDetail}.
 *
 * <p>Hérite de {@link ResponseEntityExceptionHandler}, qui couvre déjà les erreurs de Spring MVC
 * (JSON illisible, méthode non supportée, paramètre manquant...) au même format. Les erreurs
 * métier passent toutes par {@link ApiException} : ajouter une règle = créer une classe qui
 * étend {@code ApiException}, sans toucher à ce handler.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ProblemDetail onApiException(ApiException e) {
        if (e.getStatus().is5xxServerError()) {
            // Détail technique dans les logs uniquement : jamais d'URL ni de secret côté client
            log.error("{} ({}) : {}", e.getTitle(), e.getCode(), e.getMessage(), e);
        } else {
            log.debug("{} ({}) : {}", e.getTitle(), e.getCode(), e.getMessage());
        }
        return problem(e.getStatus(), e.getTitle(), e.getDetail(), e.getCode());
    }

    /**
     * Levée par Spring avant le contrôleur quand spring.servlet.multipart.max-file-size est dépassé.
     *
     * <p>Pas de {@code @ExceptionHandler} ici : la classe parente (Spring 7) traite déjà cette exception,
     * et deux handlers pour la même exception empêchent le démarrage (« Ambiguous @ExceptionHandler »).
     * On personnalise donc le corps de la réponse dans {@link #handleExceptionInternal}.
     */
    ProblemDetail onUploadTooLarge(MaxUploadSizeExceededException e) {
        return problem(HttpStatus.PAYLOAD_TOO_LARGE, "Fichier invalide", "Fichier trop volumineux.", "FILE_TOO_LARGE");
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (ex instanceof MaxUploadSizeExceededException tooLarge) {
            return super.handleExceptionInternal(ex, onUploadTooLarge(tooLarge), headers, HttpStatus.PAYLOAD_TOO_LARGE, request);
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    /** {@code @Valid} sur un corps JSON : liste des champs en erreur dans la propriété {@code errors}. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(f -> errors.putIfAbsent(f.getField(), String.valueOf(f.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors()
                .forEach(g -> errors.putIfAbsent(g.getObjectName(), String.valueOf(g.getDefaultMessage())));
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Requête invalide",
                "Certains champs sont invalides.", "VALIDATION_ERROR");
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().headers(headers).body(problem);
    }

    /** {@code @Validated} sur un paramètre de méthode (query param, path variable). */
    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail onConstraintViolation(ConstraintViolationException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> v : e.getConstraintViolations()) {
            errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage());
        }
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Requête invalide",
                "Certains paramètres sont invalides.", "VALIDATION_ERROR");
        problem.setProperty("errors", errors);
        return problem;
    }

    /** Filet de sécurité : une erreur inattendue ne doit jamais exposer de trace ni de détail interne. */
    @ExceptionHandler(Exception.class)
    ProblemDetail onUnexpected(Exception e) throws Exception {
        // Les refus de sécurité ont leur propre traitement (401/403) : on les laisse remonter
        if (e instanceof AccessDeniedException || e instanceof AuthenticationException) {
            throw e;
        }
        log.error("Erreur inattendue", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne",
                "Une erreur inattendue est survenue.", "INTERNAL_ERROR");
    }

    private static ProblemDetail problem(HttpStatusCode status, String title, String detail, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code);
        return problem;
    }
}
