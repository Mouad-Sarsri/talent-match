package com.backend.common.exception;

import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import com.backend.security.IdentityUserNotFoundException;
import com.backend.security.KeycloakAdminException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static String code(ProblemDetail p) {
        return String.valueOf(p.getProperties().get("code"));
    }

    @Test
    void businessException_keepsStatusTitleCodeAndMessage() {
        ProblemDetail p = handler.onApiException(new AlreadyAppliedException());

        assertThat(p.getStatus()).isEqualTo(409);
        assertThat(p.getTitle()).isEqualTo("Déjà postulé");
        assertThat(code(p)).isEqualTo("ALREADY_APPLIED");
        assertThat(p.getDetail()).isEqualTo("Vous avez déjà postulé à cette offre.");
    }

    @Test
    void notFound_includesIdentifier() {
        UUID id = UUID.randomUUID();
        ProblemDetail p = handler.onApiException(new OfferNotFoundException(id));

        assertThat(p.getStatus()).isEqualTo(404);
        assertThat(code(p)).isEqualTo("OFFER_NOT_FOUND");
        assertThat(p.getDetail()).contains(id.toString());
    }

    @Test
    void genericNotFound_usesDefaultCode() {
        ProblemDetail p = handler.onApiException(new ResourceNotFoundException("Utilisateur", "42"));

        assertThat(p.getStatus()).isEqualTo(404);
        assertThat(code(p)).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(p.getDetail()).isEqualTo("Utilisateur introuvable : 42");
    }

    @Test
    void specificNotFound_isAlsoAResourceNotFound() {
        assertThat(new OfferNotFoundException(UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class);
        assertThat(new CvNotFoundException()).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void genericConflictBadRequestAndForbidden_mapToTheirStatus() {
        assertThat(handler.onApiException(new ConflictException("doublon")).getStatus()).isEqualTo(409);
        assertThat(handler.onApiException(new BadRequestException("valeur absurde")).getStatus()).isEqualTo(400);
        ProblemDetail forbidden = handler.onApiException(new ForbiddenOperationException("pas à vous"));
        assertThat(forbidden.getStatus()).isEqualTo(403);
        assertThat(code(forbidden)).isEqualTo("FORBIDDEN");
        assertThat(new AlreadyAppliedException()).isInstanceOf(ConflictException.class);
    }

    @Test
    void genericRuleExceptions_useTheirOwnStatusAndCode() {
        ProblemDetail p = handler.onApiException(new AccountException(HttpStatus.BAD_REQUEST, "NO_EMAIL", "pas d'e-mail"));

        assertThat(p.getStatus()).isEqualTo(400);
        assertThat(code(p)).isEqualTo("NO_EMAIL");
        assertThat(p.getTitle()).isEqualTo("Opération refusée");
    }

    @Test
    void invalidTransition_listsAllowedStatuses() {
        ProblemDetail p = handler.onApiException(
                new InvalidStatusTransitionException("REJECTED", "VIEWED", java.util.List.of()));

        assertThat(code(p)).isEqualTo("INVALID_STATUS_TRANSITION");
        assertThat(p.getDetail()).contains("aucun (statut définitif)");
    }

    @Test
    void notOfferOwner_messageDependsOnAction() {
        assertThat(NotOfferOwnerException.toEdit().getMessage()).contains("modifier");
        assertThat(NotOfferOwnerException.toHandleApplications().getMessage()).contains("candidatures");
        assertThat(code(handler.onApiException(NotOfferOwnerException.toEdit()))).isEqualTo("NOT_OFFER_OWNER");
    }

    @Test
    void mlUnavailable_hidesTechnicalDetail() {
        ProblemDetail p = handler.onApiException(new MlUnavailableException("Connection refused: ml:8000"));

        assertThat(p.getStatus()).isEqualTo(503);
        assertThat(p.getDetail()).doesNotContain("ml:8000");
    }

    @Test
    void mlRejected_userError_exposesMlCodeAndMessage() {
        ProblemDetail p = handler.onApiException(new MlRejectedException(415, "UNSUPPORTED_FORMAT", "Format .exe non supporté"));

        assertThat(p.getStatus()).isEqualTo(415);
        assertThat(code(p)).isEqualTo("UNSUPPORTED_FORMAT");
        assertThat(p.getTitle()).isEqualTo("Document refusé");
        assertThat(p.getDetail()).isEqualTo("Format .exe non supporté");
    }

    @Test
    void mlRejected_contractBug_becomesBadGatewayWithoutDetail() {
        ProblemDetail p = handler.onApiException(new MlRejectedException(422, "VALIDATION", "field required: text"));

        assertThat(p.getStatus()).isEqualTo(502);
        assertThat(p.getDetail()).doesNotContain("field required");
    }

    @Test
    void keycloakFailure_isServiceUnavailableAndOpaque() {
        ProblemDetail p = handler.onApiException(new KeycloakAdminException("401 on http://keycloak:8080/admin"));

        assertThat(p.getStatus()).isEqualTo(503);
        assertThat(code(p)).isEqualTo("IDENTITY_SERVICE_UNAVAILABLE");
        assertThat(p.getDetail()).doesNotContain("keycloak:8080");
    }

    @Test
    void keycloakUserNotFound_isNotFound() {
        ProblemDetail p = handler.onApiException(new IdentityUserNotFoundException(UUID.randomUUID()));

        assertThat(p.getStatus()).isEqualTo(404);
        assertThat(code(p)).isEqualTo("ACCOUNT_NOT_FOUND");
    }

    @Test
    void uploadTooLarge_is413() {
        ProblemDetail p = handler.onUploadTooLarge(new MaxUploadSizeExceededException(1));

        assertThat(p.getStatus()).isEqualTo(413);
        assertThat(code(p)).isEqualTo("FILE_TOO_LARGE");
    }

    @Test
    void unexpectedError_isOpaque500() throws Exception {
        ProblemDetail p = handler.onUnexpected(new IllegalStateException("secret internal state"));

        assertThat(p.getStatus()).isEqualTo(500);
        assertThat(code(p)).isEqualTo("INTERNAL_ERROR");
        assertThat(p.getDetail()).doesNotContain("secret");
    }

    @Test
    void securityExceptions_areRethrownToSpringSecurity() {
        assertThatThrownBy(() -> handler.onUnexpected(new AccessDeniedException("no")))
                .isInstanceOf(AccessDeniedException.class);
    }
}
