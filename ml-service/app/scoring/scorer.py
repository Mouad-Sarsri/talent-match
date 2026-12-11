"""Calcul du score de matching candidat <-> offre (0 à 100) et de son explication.

    score = 100 × ( w_sem·S_sem + w_comp·S_comp + w_exp·S_exp ) / Σ poids actifs

  - S_sem  : similarité cosinus des embeddings, recalibrée de [floor, ceil] vers [0, 1].
             Le cosinus brut des modèles MiniLM tombe rarement sous 0,2 ni au-dessus
             de 0,8 : sans recalibrage, tous les scores se tasseraient dans 40–70 %.
  - S_comp : (requises trouvées + 0,5 × souhaitées trouvées) / (requises + 0,5 × souhaitées)
  - S_exp  : min(1, années du candidat / années minimales demandées)

Une composante sans donnée (offre sans compétence requise, sans exigence d'expérience)
est retirée du calcul et ses poids sont redistribués : elle ne pénalise ni ne favorise.
Le détail complet est renvoyé pour l'explicabilité (stocké dans `scoreDetails`).
"""
from dataclasses import dataclass

import numpy as np

from app.config import Settings, get_settings
from app.errors import InvalidInputError
from app.nlp.skill_extractor import SkillExtractor, get_skill_extractor

NICE_TO_HAVE_WEIGHT = 0.5


@dataclass
class OfferProfile:
    embedding: list[float]
    required_skills: list[str]
    nice_to_have_skills: list[str]
    min_years_experience: float | None


@dataclass
class CandidateProfile:
    embedding: list[float]
    skills: list[str]
    years_experience: float | None


def cosine_similarity(a: list[float], b: list[float]) -> float:
    if len(a) != len(b):
        raise InvalidInputError(
            f"Dimensions d'embeddings différentes ({len(a)} vs {len(b)})."
        )
    va, vb = np.asarray(a, dtype=float), np.asarray(b, dtype=float)
    na, nb = np.linalg.norm(va), np.linalg.norm(vb)
    if na == 0 or nb == 0:
        raise InvalidInputError("Embedding nul : similarité indéfinie.")
    return float(np.dot(va, vb) / (na * nb))


def _clamp01(x: float) -> float:
    return max(0.0, min(1.0, x))


def compute_score(
    candidate: CandidateProfile,
    offer: OfferProfile,
    settings: Settings | None = None,
    extractor: SkillExtractor | None = None,
) -> dict:
    settings = settings or get_settings()
    extractor = extractor or get_skill_extractor()

    # --- Sémantique ---
    cosine_raw = cosine_similarity(candidate.embedding, offer.embedding)
    span = max(settings.cosine_ceil - settings.cosine_floor, 1e-9)
    s_sem = _clamp01((cosine_raw - settings.cosine_floor) / span)

    components: list[tuple[str, float, float]] = [("semantic", s_sem, settings.weight_semantic)]

    # --- Compétences ---
    cand_skills = {extractor.canonicalize(s).lower(): extractor.canonicalize(s) for s in candidate.skills}
    required = _dedupe(extractor, offer.required_skills)
    nice = [s for s in _dedupe(extractor, offer.nice_to_have_skills) if s.lower() not in {r.lower() for r in required}]

    matched_req = [s for s in required if s.lower() in cand_skills]
    missing_req = [s for s in required if s.lower() not in cand_skills]
    matched_nice = [s for s in nice if s.lower() in cand_skills]

    skills_detail: dict = {
        "score": None,
        "matched_required": matched_req,
        "missing_required": missing_req,
        "matched_nice_to_have": matched_nice,
        "missing_nice_to_have": [s for s in nice if s.lower() not in cand_skills],
    }
    denominator = len(required) + NICE_TO_HAVE_WEIGHT * len(nice)
    if denominator > 0:
        s_comp = _clamp01((len(matched_req) + NICE_TO_HAVE_WEIGHT * len(matched_nice)) / denominator)
        skills_detail["score"] = round(s_comp, 4)
        components.append(("skills", s_comp, settings.weight_skills))

    # --- Expérience ---
    exp_detail: dict = {
        "score": None,
        "candidate_years": candidate.years_experience,
        "required_years": offer.min_years_experience,
    }
    if offer.min_years_experience and offer.min_years_experience > 0:
        s_exp = _clamp01((candidate.years_experience or 0.0) / offer.min_years_experience)
        exp_detail["score"] = round(s_exp, 4)
        components.append(("experience", s_exp, settings.weight_experience))

    total_weight = sum(w for _, _, w in components)
    if total_weight <= 0:
        raise InvalidInputError("Somme des poids de scoring nulle : vérifiez la configuration.")
    effective_weights = {name: round(w / total_weight, 4) for name, _, w in components}
    total = 100.0 * sum(value * w for _, value, w in components) / total_weight

    return {
        "score": round(total, 1),
        "semantic": {"cosine_raw": round(cosine_raw, 4), "score": round(s_sem, 4)},
        "skills": skills_detail,
        "experience": exp_detail,
        "weights": effective_weights,
    }


def _dedupe(extractor: SkillExtractor, skills: list[str]) -> list[str]:
    seen: dict[str, str] = {}
    for s in skills:
        canon = extractor.canonicalize(s)
        seen.setdefault(canon.lower(), canon)
    return list(seen.values())
