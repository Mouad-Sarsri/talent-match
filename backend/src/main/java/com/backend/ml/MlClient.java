package com.backend.ml;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.backend.ml.MlDtos.BatchCandidate;
import com.backend.ml.MlDtos.BatchScoreResult;
import com.backend.ml.MlDtos.CandidateProfile;
import com.backend.ml.MlDtos.EmbedRequest;
import com.backend.ml.MlDtos.EmbedResult;
import com.backend.ml.MlDtos.OfferProfile;
import com.backend.ml.MlDtos.ParsedCv;
import com.backend.ml.MlDtos.ScoreBatchRequest;
import com.backend.ml.MlDtos.ScoreBatchResponse;
import com.backend.ml.MlDtos.ScoreRequest;
import com.backend.ml.MlDtos.ScoreResult;
import com.backend.ml.MlDtos.Skill;
import com.backend.ml.MlDtos.SuggestSkillsRequest;
import com.backend.ml.MlDtos.SuggestSkillsResponse;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Point d'accès unique au service ML (FastAPI) pour tout le backend.
 *
 * <p>Les autres features (cv, offer, application) dépendent de cette classe et d'elle
 * seule : aucune ne connaît l'URL, le format JSON ni la gestion d'erreurs du service ML.
 *
 * <p>Tous les appels sont des fonctions pures (aucun état côté ML), donc rejouables sans
 * risque. <b>Ne pas les appeler à l'intérieur d'une transaction JPA</b> : un appel de
 * plusieurs secondes garderait une connexion à la base occupée pour rien.
 */
@Component
@Slf4j
public class MlClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final MlProperties properties;

    public MlClient(
            @Qualifier("mlRestClient") RestClient restClient,
            ObjectMapper objectMapper,
            MlProperties properties) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    // ------------------------------------------------------------------ CV

    /** Analyse un CV (PDF, DOCX, TXT) : champs extraits, compétences, expérience et embedding. */
    public ParsedCv parseCv(String filename, byte[] content) {
        return parseCv(filename, content, List.of());
    }

    /**
     * @param vocabulary noms de compétences supplémentaires à reconnaître dans le CV (en plus du
     *                   référentiel du ML) ; vide = référentiel seul
     */
    public ParsedCv parseCv(String filename, byte[] content, List<String> vocabulary) {
        return execute("parse-cv", () -> {
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new ByteArrayResource(content) {
                @Override
                public String getFilename() {
                    return filename;
                }
            });
            if (!vocabulary.isEmpty()) {
                body.add("extra_skills", String.join("\n", vocabulary));
            }
            return required(restClient.post()
                    .uri("/ml/parse-cv")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, this::raise)
                    .body(ParsedCv.class));
        });
    }

    // ------------------------------------------------------------------ embeddings

    /** Embedding d'un texte libre (description d'une offre, par exemple). */
    public EmbedResult embed(String text) {
        return post("embed", "/ml/embed", new EmbedRequest(text), EmbedResult.class);
    }

    // ------------------------------------------------------------------ compétences

    /**
     * Suggère des compétences détectées dans un texte d'offre.
     *
     * @param alreadySelected compétences déjà cochées, exclues des suggestions
     */
    public List<Skill> suggestSkills(String text, Collection<String> alreadySelected) {
        List<String> exclude = alreadySelected == null ? List.of() : List.copyOf(alreadySelected);
        SuggestSkillsResponse response = post(
                "suggest-skills", "/ml/suggest-skills", new SuggestSkillsRequest(text, exclude),
                SuggestSkillsResponse.class);
        return response.suggestions() == null ? List.of() : response.suggestions();
    }

    // ------------------------------------------------------------------ scoring

    /** Score d'un candidat pour une offre, avec le détail explicable. */
    public ScoreResult score(OfferProfile offer, CandidateProfile candidate) {
        return post("score", "/ml/score", new ScoreRequest(orEmpty(offer), candidate), ScoreResult.class);
    }

    /** Classe toutes les candidatures d'une offre en un seul appel (résultat trié, rang 1 = meilleur). */
    public List<BatchScoreResult> scoreBatch(OfferProfile offer, List<BatchCandidate> candidates) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        ScoreBatchResponse response = post(
                "score-batch", "/ml/score-batch", new ScoreBatchRequest(orEmpty(offer), candidates),
                ScoreBatchResponse.class);
        return response.results() == null ? List.of() : response.results();
    }

    // ================================================================== interne

    private <T> T post(String operation, String path, Object body, Class<T> responseType) {
        return execute(operation, () -> required(restClient.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, this::raise)
                .body(responseType)));
    }

    /**
     * Exécute l'appel avec nouvelle tentative uniquement sur indisponibilité (réseau, timeout,
     * 5xx). Un refus 4xx n'est jamais rejoué : le résultat serait identique.
     */
    private <T> T execute(String operation, Supplier<T> call) {
        for (int attempt = 0; ; attempt++) {
            MlUnavailableException failure;
            try {
                return call.get();
            } catch (MlUnavailableException e) {
                failure = e;
            } catch (RestClientException e) { // réseau, timeout, réponse illisible
                failure = new MlUnavailableException(
                        "Service ML injoignable, trop lent ou réponse invalide (" + operation + ")", e);
            }
            if (attempt >= properties.retries()) {
                throw failure;
            }
            log.warn("Appel ML '{}' échoué (tentative {}/{}) : {}",
                    operation, attempt + 1, properties.retries() + 1, failure.getMessage());
        }
    }

    /** Convertit une réponse HTTP d'erreur en exception métier. */
    private void raise(HttpRequest request, ClientHttpResponse response) throws IOException {
        int status = response.getStatusCode().value();
        String code = "ML_ERROR";
        String detail = "Erreur du service ML (HTTP " + status + ")";
        try {
            JsonNode node = objectMapper.readTree(response.getBody());
            if (node.hasNonNull("code")) {
                code = text(node.get("code"));
            }
            JsonNode d = node.get("detail");
            if (d != null && !d.isNull()) {
                // Erreur métier : texte. Erreur de validation FastAPI : tableau d'objets.
                detail = text(d);
            }
        } catch (IOException | RuntimeException ignored) {
            // corps absent ou non JSON : on garde le message générique
        }

        if (status >= 500) {
            throw new MlUnavailableException(detail);
        }
        throw new MlRejectedException(status, code, detail);
    }

    /** Texte d'un nœud JSON (sans guillemets) : indépendant des renommages d'API entre versions de Jackson. */
    private static String text(JsonNode node) {
        String raw = node.toString();
        return raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"") ? raw.substring(1, raw.length() - 1) : raw;
    }

    private static <T> T required(T body) {
        if (body == null) {
            throw new MlUnavailableException("Réponse vide du service ML");
        }
        return body;
    }

    private static OfferProfile orEmpty(OfferProfile offer) {
        return new OfferProfile(
                offer.embedding(),
                offer.requiredSkills() == null ? List.of() : offer.requiredSkills(),
                offer.niceToHaveSkills() == null ? List.of() : offer.niceToHaveSkills(),
                offer.minYearsExperience());
    }
}
