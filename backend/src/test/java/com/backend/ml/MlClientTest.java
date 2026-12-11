package com.backend.ml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import tools.jackson.databind.json.JsonMapper;
import com.backend.ml.MlDtos.BatchCandidate;
import com.backend.ml.MlDtos.BatchScoreResult;
import com.backend.ml.MlDtos.CandidateProfile;
import com.backend.ml.MlDtos.OfferProfile;
import com.backend.ml.MlDtos.ParsedCv;
import com.backend.ml.MlDtos.ScoreResult;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Tests du client sans réseau ni service ML : le serveur HTTP est simulé. */
class MlClientTest {

    private static final String SCORE_JSON = """
            {"score": 83.3,
             "semantic": {"cosine_raw": 0.91, "score": 1.0},
             "skills": {"score": 0.4444,
                        "matched_required": ["Java", "Spring Boot"],
                        "missing_required": ["PostgreSQL", "Docker"],
                        "matched_nice_to_have": [], "missing_nice_to_have": ["Kubernetes"]},
             "experience": {"score": 1.0, "candidate_years": 5.0, "required_years": 3.0},
             "weights": {"semantic": 0.6, "skills": 0.3, "experience": 0.1}}
            """;

    private MockRestServiceServer server;
    private MlClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://ml");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new MlClient(
                builder.build(),
                new JsonMapper(),
                new MlProperties("http://ml", Duration.ofSeconds(1), Duration.ofSeconds(1), 1));
    }

    @Test
    void parseCv_sendsMultipartAndMapsSnakeCaseResponse() {
        server.expect(requestTo("http://ml/ml/parse-cv"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", startsWith("multipart/form-data")))
                .andExpect(content().string(containsString("filename=\"cv.pdf\"")))
                .andRespond(withSuccess("""
                        {"full_name": "Sarah Benali", "email": "sarah@example.com", "phone": null,
                         "linkedin_url": null, "github_url": null, "education_level": "Bac+5",
                         "languages": ["Français"], "years_experience": 4.5,
                         "skills": [{"name": "Java", "category": "language", "mentions": 3}],
                         "experiences": [{"job_title": "Développeuse", "company_name": "Acme",
                                          "start_date": "2021-03", "end_date": null, "current": true,
                                          "description": "API"}],
                         "educations": [{"degree": "Master", "institution": "ENSA",
                                         "start_year": 2019, "end_year": 2021}],
                         "sections_found": ["experience"], "raw_text": "texte",
                         "embedding": [0.5, -0.5], "embedding_model": "minilm",
                         "warnings": [], "champ_futur_inconnu": true}
                        """, MediaType.APPLICATION_JSON));

        ParsedCv cv = client.parseCv("cv.pdf", "contenu".getBytes());

        assertThat(cv.fullName()).isEqualTo("Sarah Benali");
        assertThat(cv.educationLevel()).isEqualTo("Bac+5");
        assertThat(cv.yearsExperience()).isEqualTo(4.5);
        assertThat(cv.skills()).extracting("name").containsExactly("Java");
        assertThat(cv.experiences()).extracting("jobTitle", "startDate", "current")
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Développeuse", "2021-03", true));
        assertThat(cv.educations()).extracting("institution", "endYear")
                .containsExactly(org.assertj.core.groups.Tuple.tuple("ENSA", 2021));
        assertThat(cv.embedding()).containsExactly(0.5f, -0.5f);
        server.verify();
    }

    @Test
    void parseCv_withVocabulary_sendsItAsOneNamePerLine() {
        server.expect(requestTo("http://ml/ml/parse-cv"))
                .andExpect(content().string(containsString("name=\"extra_skills\"")))
                .andExpect(content().string(containsString("Soins infirmiers\nGestion de caisse")))
                .andRespond(withSuccess("{\"years_experience\": 0, \"skills\": [], \"embedding\": [0.5]}", MediaType.APPLICATION_JSON));

        client.parseCv("cv.pdf", "contenu".getBytes(), java.util.List.of("Soins infirmiers", "Gestion de caisse"));

        server.verify();
    }

    @Test
    void parseCv_withoutVocabulary_omitsTheField() {
        server.expect(requestTo("http://ml/ml/parse-cv"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("extra_skills"))))
                .andRespond(withSuccess("{\"years_experience\": 0, \"skills\": [], \"embedding\": [0.5]}", MediaType.APPLICATION_JSON));

        client.parseCv("cv.pdf", "contenu".getBytes());

        server.verify();
    }

    @Test
    void embed_sendsTextAndReturnsVector() {
        server.expect(requestTo("http://ml/ml/embed"))
                .andExpect(jsonPath("$.text").value("Offre Java"))
                .andRespond(withSuccess(
                        "{\"embedding\": [1.0, 0.0], \"dimension\": 2, \"model\": \"minilm\"}",
                        MediaType.APPLICATION_JSON));

        var result = client.embed("Offre Java");

        assertThat(result.dimension()).isEqualTo(2);
        assertThat(result.embedding()).containsExactly(1.0f, 0.0f);
    }

    @Test
    void suggestSkills_sendsExcludedSkills() {
        server.expect(requestTo("http://ml/ml/suggest-skills"))
                .andExpect(jsonPath("$.exclude[0]").value("Java"))
                .andRespond(withSuccess("""
                        {"suggestions": [{"name": "Kubernetes", "category": "devops", "mentions": 1}]}
                        """, MediaType.APPLICATION_JSON));

        var suggestions = client.suggestSkills("Java et Kubernetes", List.of("Java"));

        assertThat(suggestions).extracting("name").containsExactly("Kubernetes");
    }

    @Test
    void score_usesSnakeCaseRequestAndMapsDetails() {
        server.expect(requestTo("http://ml/ml/score"))
                .andExpect(jsonPath("$.offer.required_skills[0]").value("Java"))
                .andExpect(jsonPath("$.offer.min_years_experience").value(3.0))
                .andExpect(jsonPath("$.candidate.years_experience").value(5.0))
                .andRespond(withSuccess(SCORE_JSON, MediaType.APPLICATION_JSON));

        ScoreResult result = client.score(
                new OfferProfile(new float[] {1f, 0f}, List.of("Java"), null, 3.0),
                new CandidateProfile(new float[] {1f, 0f}, List.of("Java"), 5.0));

        assertThat(result.score()).isEqualTo(83.3);
        assertThat(result.semantic().cosineRaw()).isEqualTo(0.91);
        assertThat(result.skills().missingRequired()).containsExactly("PostgreSQL", "Docker");
        assertThat(result.experience().candidateYears()).isEqualTo(5.0);
        assertThat(result.weights()).containsEntry("semantic", 0.6);
    }

    @Test
    void scoreBatch_returnsRankedResults() {
        server.expect(requestTo("http://ml/ml/score-batch"))
                .andExpect(jsonPath("$.candidates[0].id").value("app-1"))
                .andRespond(withSuccess("""
                        {"results": [
                          {"id": "app-1", "rank": 1, "score": 90.0,
                           "semantic": {"cosine_raw": 0.9, "score": 1.0},
                           "skills": {"score": null, "matched_required": [], "missing_required": [],
                                      "matched_nice_to_have": [], "missing_nice_to_have": []},
                           "experience": {"score": null, "candidate_years": null, "required_years": null},
                           "weights": {"semantic": 1.0}}]}
                        """, MediaType.APPLICATION_JSON));

        List<BatchScoreResult> results = client.scoreBatch(
                new OfferProfile(new float[] {1f}, List.of(), List.of(), null),
                List.of(new BatchCandidate("app-1", new float[] {1f}, List.of(), null)));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).id()).isEqualTo("app-1");
        assertThat(results.get(0).rank()).isEqualTo(1);
        assertThat(results.get(0).skills().score()).isNull();
    }

    @Test
    void scoreBatch_withNoCandidates_doesNotCallMlService() {
        assertThat(client.scoreBatch(new OfferProfile(new float[] {1f}, null, null, null), List.of()))
                .isEmpty();
        server.verify(); // aucune requête attendue, aucune reçue
    }

    // ------------------------------------------------------------------ erreurs

    @Test
    void userError_isRejectedWithCodeAndNotRetried() {
        server.expect(ExpectedCount.once(), requestTo("http://ml/ml/parse-cv"))
                .andRespond(withStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"code\": \"UNSUPPORTED_FORMAT\", \"detail\": \"Format '.exe' non supporté.\"}"));

        assertThatThrownBy(() -> client.parseCv("cv.exe", new byte[] {1}))
                .isInstanceOfSatisfying(MlRejectedException.class, e -> {
                    assertThat(e.getMlStatus()).isEqualTo(415);
                    assertThat(e.getMlCode()).isEqualTo("UNSUPPORTED_FORMAT");
                    assertThat(e.isUserError()).isTrue();
                    assertThat(e.getMessage()).contains(".exe");
                });
        server.verify();
    }

    @Test
    void fastApiValidationError_isRejectedButNotAUserError() {
        server.expect(requestTo("http://ml/ml/embed"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"detail\": [{\"loc\": [\"body\", \"text\"], \"msg\": \"field required\"}]}"));

        assertThatThrownBy(() -> client.embed("x"))
                .isInstanceOfSatisfying(MlRejectedException.class, e -> {
                    assertThat(e.isUserError()).isFalse();
                    assertThat(e.getMessage()).contains("field required");
                });
    }

    @Test
    void serverError_isRetriedOnceThenUnavailable() {
        server.expect(ExpectedCount.times(2), requestTo("http://ml/ml/embed"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.embed("x")).isInstanceOf(MlUnavailableException.class);
        server.verify(); // exactement 2 requêtes : 1 appel + 1 nouvelle tentative
    }

    @Test
    void transientServerError_isRecoveredByRetry() {
        server.expect(requestTo("http://ml/ml/embed")).andRespond(withServerError());
        server.expect(requestTo("http://ml/ml/embed"))
                .andRespond(withSuccess(
                        "{\"embedding\": [1.0], \"dimension\": 1, \"model\": \"m\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.embed("x").dimension()).isEqualTo(1);
        server.verify();
    }
}
