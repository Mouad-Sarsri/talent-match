package com.backend.cv.service;

import com.backend.common.exception.CvNotEditableException;
import com.backend.common.exception.CvNotFoundException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.cv.dto.CvResponse;
import com.backend.cv.dto.CvUpdateRequest;
import com.backend.cv.dto.CvUpdateRequest.EducationInput;
import com.backend.cv.dto.CvUpdateRequest.ExperienceInput;
import com.backend.cv.dto.CvUpdateRequest.SkillInput;
import com.backend.cv.entity.Cv;
import com.backend.cv.entity.CvEducation;
import com.backend.cv.entity.CvExperience;
import com.backend.cv.entity.CvSkill;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.entity.SkillSource;
import com.backend.cv.repository.CvRepository;
import com.backend.ml.MlDtos.Education;
import com.backend.ml.MlDtos.Experience;
import com.backend.ml.MlDtos.ParsedCv;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class CvPersistenceTest {

    private static final UUID CANDIDATE = UUID.randomUUID();

    @Mock CvRepository repository;
    @Mock ApplicationEventPublisher events;

    private CvPersistence persistence;

    @BeforeEach
    void setUp() {
        persistence = new CvPersistence(repository, events);
    }

    private static Cv cv(ParsingStatus status, int attempts) {
        Cv cv = new Cv(UUID.randomUUID(), CANDIDATE, "cv.pdf", 100, "key");
        cv.setParsingStatus(status);
        cv.setParsingAttempts(attempts);
        return cv;
    }

    private static CvUpdateRequest request(List<SkillInput> skills) {
        return request(skills, null, null);
    }

    private static CvUpdateRequest request(List<SkillInput> skills, List<ExperienceInput> experiences,
                                           List<EducationInput> educations) {
        return new CvUpdateRequest(" Sarah ", "", null, null, null, "Bac+5",
                List.of("Français", "Français", "Anglais"), 5.0, skills, experiences, educations);
    }

    private Cv currentCv() {
        Cv current = cv(ParsingStatus.DONE, 1);
        current.setCurrentVersion(true);
        current.replaceExperiences(List.of(new CvExperience("Ancien poste", "Ancienne SA", "2015", "2016", false, null)));
        current.replaceEducations(List.of(new CvEducation("Ancien diplôme", "Ancienne école", 2010, 2013)));
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.of(current));
        return current;
    }

    /** ParsedCv de test dont seules les listes expériences/formations varient. */
    private static ParsedCv parsedWith(List<Experience> experiences, List<Education> educations) {
        ParsedCv base = CvTestData.parsed(CvTestData.validEmbedding());
        return new ParsedCv(base.fullName(), base.email(), base.phone(), base.linkedinUrl(), base.githubUrl(),
                base.educationLevel(), base.languages(), base.yearsExperience(), base.skills(),
                experiences, educations, base.sectionsFound(), base.rawText(), base.embedding(),
                base.embeddingModel(), base.warnings());
    }

    // ------------------------------------------------------------------ correction manuelle

    @Test
    void update_keepsExtractedSkills_marksNewOnesManual_dropsRemoved() {
        Cv current = cv(ParsingStatus.DONE, 1);
        current.setCurrentVersion(true);
        current.replaceSkills(List.of(
                new CvSkill("Java", "language", 3, SkillSource.EXTRACTED),
                new CvSkill("Docker", "devops", 1, SkillSource.EXTRACTED)));
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.of(current));

        CvResponse response = persistence.update(CANDIDATE, request(List.of(
                new SkillInput("java", null),            // déjà extraite (casse différente)
                new SkillInput("Kubernetes", "devops"),  // ajoutée à la main
                new SkillInput("JAVA", null))));         // doublon ignoré

        assertThat(response.skills()).extracting("name", "source")
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Java", SkillSource.EXTRACTED),
                        org.assertj.core.groups.Tuple.tuple("Kubernetes", SkillSource.MANUAL));
        assertThat(response.fullName()).isEqualTo("Sarah");     // espaces retirés
        assertThat(response.email()).isNull();                  // chaîne vide -> null
        assertThat(response.languages()).containsExactly("Français", "Anglais"); // doublon retiré
        assertThat(response.yearsExperience()).isEqualTo(5.0);
        verify(events).publishEvent(new CvReadyEvent(CANDIDATE, current.getId()));
    }

    @Test
    void update_replacesExperiencesAndEducations_andDropsEmptyEntries() {
        Cv current = currentCv();

        CvResponse response = persistence.update(CANDIDATE, request(List.of(),
                List.of(new ExperienceInput(" Développeur ", "Acme", "2021-03", "2022", false, "  "),
                        new ExperienceInput(null, " ", "2020", null, false, "orphelin sans titre ni société")),
                List.of(new EducationInput("Master", "ENSA", 2019, 2021),
                        new EducationInput(" ", null, 2010, 2012))));

        assertThat(response.experiences()).hasSize(1);
        assertThat(response.experiences().get(0).jobTitle()).isEqualTo("Développeur");
        assertThat(response.experiences().get(0).description()).isNull();
        assertThat(response.educations()).extracting("degree").containsExactly("Master");
        assertThat(current.getExperiences()).hasSize(1);
    }

    @Test
    void update_withNullLists_leavesExperiencesAndEducationsUntouched() {
        Cv current = currentCv();

        CvResponse response = persistence.update(CANDIDATE, request(List.of()));

        assertThat(response.experiences()).extracting("jobTitle").containsExactly("Ancien poste");
        assertThat(response.educations()).extracting("degree").containsExactly("Ancien diplôme");
        assertThat(current.getExperiences()).hasSize(1);
    }

    @Test
    void update_withEmptyLists_clearsThem() {
        currentCv();

        CvResponse response = persistence.update(CANDIDATE, request(List.of(), List.of(), List.of()));

        assertThat(response.experiences()).isEmpty();
        assertThat(response.educations()).isEmpty();
    }

    @Test
    void update_currentJobHasNoEndDate() {
        currentCv();

        CvResponse response = persistence.update(CANDIDATE, request(List.of(),
                List.of(new ExperienceInput("Dev", "Acme", "2023", "2024", true, null)), null));

        assertThat(response.experiences().get(0).current()).isTrue();
        assertThat(response.experiences().get(0).endDate()).isNull();
    }

    @Test
    void update_whenOnlyAPendingCvExists_isRefusedAsNotEditable() {
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.empty());
        when(repository.findFirstByCandidateIdOrderByUploadedAtDesc(CANDIDATE))
                .thenReturn(Optional.of(cv(ParsingStatus.PENDING, 1)));

        assertThatThrownBy(() -> persistence.update(CANDIDATE, request(List.of())))
                .isInstanceOf(CvNotEditableException.class);
        verifyNoInteractions(events);
    }

    @Test
    void update_whenNoCvAtAll_isNotFound() {
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.empty());
        when(repository.findFirstByCandidateIdOrderByUploadedAtDesc(CANDIDATE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> persistence.update(CANDIDATE, request(List.of())))
                .isInstanceOf(CvNotFoundException.class);
    }

    // ------------------------------------------------------------------ validation par le candidat

    @Test
    void confirm_marksCurrentCvAsConfirmed() {
        Cv current = cv(ParsingStatus.DONE, 1);
        current.setCurrentVersion(true);
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.of(current));

        CvResponse response = persistence.confirm(CANDIDATE);

        assertThat(response.confirmed()).isTrue();
        assertThat(response.confirmedAt()).isNotNull();
        assertThat(current.isConfirmed()).isTrue();
    }

    @Test
    void confirm_isIdempotent_andKeepsTheFirstDate() {
        Cv current = cv(ParsingStatus.DONE, 1);
        current.setCurrentVersion(true);
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.of(current));

        java.time.Instant first = persistence.confirm(CANDIDATE).confirmedAt();

        assertThat(persistence.confirm(CANDIDATE).confirmedAt()).isEqualTo(first);
    }

    @Test
    void confirm_whenOnlyAPendingCvExists_isRefused() {
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.empty());
        when(repository.findFirstByCandidateIdOrderByUploadedAtDesc(CANDIDATE))
                .thenReturn(Optional.of(cv(ParsingStatus.PENDING, 1)));

        assertThatThrownBy(() -> persistence.confirm(CANDIDATE)).isInstanceOf(CvNotEditableException.class);
    }

    @Test
    void confirm_whenNoCvAtAll_isNotFound() {
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.empty());
        when(repository.findFirstByCandidateIdOrderByUploadedAtDesc(CANDIDATE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> persistence.confirm(CANDIDATE)).isInstanceOf(CvNotFoundException.class);
    }

    @Test
    void newlyParsedCv_startsUnconfirmed() {
        when(repository.saveAndFlush(org.mockito.ArgumentMatchers.any(Cv.class))).thenAnswer(i -> i.getArgument(0));

        CvResponse response = persistence.saveParsed(UUID.randomUUID(), CANDIDATE, "cv.pdf", 10, "k",
                CvTestData.parsed(CvTestData.validEmbedding()));

        assertThat(response.confirmed()).isFalse();
    }

    // ------------------------------------------------------------------ lecture

    @Test
    void findMine_fallsBackToLatestCvWhenNoneIsCurrent() {
        when(repository.findByCandidateIdAndCurrentVersionTrue(CANDIDATE)).thenReturn(Optional.empty());
        when(repository.findFirstByCandidateIdOrderByUploadedAtDesc(CANDIDATE))
                .thenReturn(Optional.of(cv(ParsingStatus.PENDING, 1)));

        assertThat(persistence.findMine(CANDIDATE).status()).isEqualTo(ParsingStatus.PENDING);
    }

    // ------------------------------------------------------------------ relance

    @Test
    void applyParsed_promotesCvToCurrentAndPublishesEvent() {
        Cv pending = cv(ParsingStatus.PENDING, 1);
        when(repository.findById(pending.getId())).thenReturn(Optional.of(pending));

        persistence.applyParsed(pending.getId(), CvTestData.parsed(CvTestData.validEmbedding()));

        assertThat(pending.getParsingStatus()).isEqualTo(ParsingStatus.DONE);
        assertThat(pending.isCurrentVersion()).isTrue();
        assertThat(pending.getParsingAttempts()).isEqualTo(2);
        assertThat(pending.getSkills()).extracting(CvSkill::getName).containsExactly("Java", "Docker");
        verify(repository).clearCurrent(CANDIDATE);
        verify(events).publishEvent(new CvReadyEvent(CANDIDATE, pending.getId()));
    }

    @Test
    void applyParsed_storesExperiencesAndEducationsFromMl() {
        Cv pending = cv(ParsingStatus.PENDING, 1);
        when(repository.findById(pending.getId())).thenReturn(Optional.of(pending));

        persistence.applyParsed(pending.getId(), CvTestData.parsed(CvTestData.validEmbedding()));

        assertThat(pending.getExperiences()).extracting(CvExperience::getJobTitle)
                .containsExactly("Développeuse Backend", "Développeuse Full Stack");
        assertThat(pending.getExperiences().get(1).isCurrent()).isTrue();
        assertThat(pending.getEducations()).extracting(CvEducation::getInstitution).containsExactly("ENSIAS");
    }

    @Test
    void applyParsed_sanitizesUnexpectedMlValues() {
        Cv pending = cv(ParsingStatus.PENDING, 1);
        when(repository.findById(pending.getId())).thenReturn(Optional.of(pending));
        String tooLong = "x".repeat(500);

        persistence.applyParsed(pending.getId(), parsedWith(
                List.of(new Experience(tooLong, "Acme", "mars 2021", "2022-13", false, null),
                        new Experience(null, null, "2020", null, false, "sans titre ni société")),
                List.of(new Education("Master", "ENSA", 1800, 2021))));

        assertThat(pending.getExperiences()).hasSize(1);               // l'entrée vide est écartée
        CvExperience kept = pending.getExperiences().get(0);
        assertThat(kept.getJobTitle()).hasSize(200);                   // tronqué à la taille de la colonne
        assertThat(kept.getStartDate()).isNull();                      // date mal formée écartée
        assertThat(kept.getEndDate()).isNull();
        assertThat(pending.getEducations().get(0).getStartYear()).isNull(); // année hors bornes écartée
        assertThat(pending.getEducations().get(0).getEndYear()).isEqualTo(2021);
    }

    @Test
    void applyParsed_toleratesAMlThatDoesNotReturnTheNewLists() {
        Cv pending = cv(ParsingStatus.PENDING, 1);
        when(repository.findById(pending.getId())).thenReturn(Optional.of(pending));

        persistence.applyParsed(pending.getId(), parsedWith(null, null));

        assertThat(pending.getExperiences()).isEmpty();
        assertThat(pending.getEducations()).isEmpty();
        assertThat(pending.getParsingStatus()).isEqualTo(ParsingStatus.DONE);
    }

    @Test
    void applyParsed_ignoresCvThatIsNoLongerPending() {
        Cv done = cv(ParsingStatus.DONE, 1);
        when(repository.findById(done.getId())).thenReturn(Optional.of(done));

        persistence.applyParsed(done.getId(), CvTestData.parsed(CvTestData.validEmbedding()));

        verifyNoInteractions(events);
        assertThat(done.getParsingAttempts()).isEqualTo(1);
    }

    @Test
    void recordFailedAttempt_givesUpAtMaxAttempts() {
        Cv pending = cv(ParsingStatus.PENDING, 4);
        when(repository.findById(pending.getId())).thenReturn(Optional.of(pending));

        persistence.recordFailedAttempt(pending.getId(), "ML down", 5);

        assertThat(pending.getParsingAttempts()).isEqualTo(5);
        assertThat(pending.getParsingStatus()).isEqualTo(ParsingStatus.FAILED);
        assertThat(pending.getParsingError()).contains("5 tentatives").contains("ML down");
    }

    @Test
    void recordFailedAttempt_belowMaxStaysPending() {
        Cv pending = cv(ParsingStatus.PENDING, 1);
        when(repository.findById(pending.getId())).thenReturn(Optional.of(pending));

        persistence.recordFailedAttempt(pending.getId(), "ML down", 5);

        assertThat(pending.getParsingAttempts()).isEqualTo(2);
        assertThat(pending.getParsingStatus()).isEqualTo(ParsingStatus.PENDING);
    }
}
