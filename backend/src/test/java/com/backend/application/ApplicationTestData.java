package com.backend.application;

import com.backend.ml.MlDtos.ExperienceDetail;
import com.backend.ml.MlDtos.ScoreResult;
import com.backend.ml.MlDtos.SemanticDetail;
import com.backend.ml.MlDtos.SkillsDetail;
import java.util.List;
import java.util.Map;

public final class ApplicationTestData {

    private ApplicationTestData() {}

    public static ScoreResult score(double value) {
        return new ScoreResult(
                value,
                new SemanticDetail(0.6, 70.0),
                new SkillsDetail(80.0, List.of("Java"), List.of("Docker"), List.of("Angular"), List.of()),
                new ExperienceDetail(100.0, 3.0, 2.0),
                Map.of("semantic", 0.6, "skills", 0.3, "experience", 0.1));
    }
}
