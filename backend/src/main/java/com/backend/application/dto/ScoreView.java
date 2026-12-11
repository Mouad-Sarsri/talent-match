package com.backend.application.dto;

import com.backend.ml.MlDtos.ExperienceDetail;
import com.backend.ml.MlDtos.ScoreResult;
import com.backend.ml.MlDtos.SemanticDetail;
import com.backend.ml.MlDtos.SkillsDetail;
import java.util.Map;

/**
 * Score expliqué. Les compétences communes et manquantes viennent directement du calcul du
 * service ML. Absent (null) tant que le score n'est pas calculé.
 */
public record ScoreView(
        double score, SemanticDetail semantic, SkillsDetail skills, ExperienceDetail experience, Map<String, Double> weights) {

    public static ScoreView from(ScoreResult r) {
        return r == null ? null : new ScoreView(r.score(), r.semantic(), r.skills(), r.experience(), r.weights());
    }
}
