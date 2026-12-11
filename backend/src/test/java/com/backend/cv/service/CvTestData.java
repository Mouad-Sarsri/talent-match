package com.backend.cv.service;

import com.backend.cv.dto.CvResponse;
import com.backend.cv.entity.ParsingStatus;
import com.backend.ml.MlDtos.Education;
import com.backend.ml.MlDtos.Experience;
import com.backend.ml.MlDtos.ParsedCv;
import com.backend.ml.MlDtos.Skill;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Données de test partagées. */
final class CvTestData {

    private CvTestData() {}

    static ParsedCv parsed(float[] embedding) {
        return new ParsedCv(
                "Sarah Benali", "sarah@example.com", "+212 6 12 34 56 78", null, null, "Bac+5",
                List.of("Français"), 4.0,
                List.of(new Skill("Java", "language", 3), new Skill("Docker", "devops", 1)),
                List.of(new Experience("Développeuse Backend", "TechCorp", "2021-01", "2023-03", false, "API REST"),
                        new Experience("Développeuse Full Stack", "StartUp SA", "2023", null, true, null)),
                List.of(new Education("Diplôme d'ingénieur", "ENSIAS", 2016, 2021)),
                List.of("experience"), "texte du cv", embedding, "minilm", List.of());
    }

    static float[] validEmbedding() {
        return new float[CvService.EMBEDDING_DIMENSION];
    }

    static CvResponse response(ParsingStatus status) {
        return new CvResponse(
                UUID.randomUUID(), "cv.pdf", status, Instant.now(), null, null, null, null, null, null, null,
                List.of(), null, List.of(), List.of(), List.of(), List.of(), null, status == ParsingStatus.DONE, false, null);
    }
}
