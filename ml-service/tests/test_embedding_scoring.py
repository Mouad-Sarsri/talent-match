import math

import pytest

from app.embedding.encoder import HashingEncoder, chunk_text
from app.errors import InvalidInputError
from app.scoring.scorer import CandidateProfile, OfferProfile, compute_score, cosine_similarity

enc = HashingEncoder(384)


# ----------------------------------------------------------------- embeddings
def test_embedding_shape_and_norm():
    v = enc.embed("Développeur Java Spring Boot")
    assert len(v) == 384
    assert math.isclose(sum(x * x for x in v), 1.0, rel_tol=1e-5)


def test_embedding_deterministic():
    assert enc.embed("Java Spring") == enc.embed("Java Spring")


def test_related_texts_closer_than_unrelated():
    a = enc.embed("Développeur Java Spring Boot PostgreSQL microservices Docker")
    b = enc.embed("Recherche développeur Java Spring Boot avec PostgreSQL et Docker")
    c = enc.embed("Chef de cuisine pâtissier boulangerie restaurant gastronomique")
    assert cosine_similarity(a, b) > cosine_similarity(a, c) + 0.3


def test_empty_text_rejected():
    with pytest.raises(InvalidInputError):
        enc.embed("   ")


def test_chunking_long_text():
    chunks = chunk_text(" ".join(f"mot{i}" for i in range(1000)))
    assert 1 < len(chunks) <= 30
    assert len(chunks[0].split()) == 120
    assert len(enc.embed(" ".join(f"mot{i}" for i in range(1000)))) == 384


# ----------------------------------------------------------------- scoring
def vec(x, y=0.0):
    n = math.hypot(x, y)
    return [x / n, y / n]


OFFER = OfferProfile(
    embedding=vec(1, 0),
    required_skills=["Java", "Spring Boot", "PostgreSQL", "Docker"],
    nice_to_have_skills=["Kubernetes"],
    min_years_experience=3,
)


def test_perfect_candidate_scores_100():
    c = CandidateProfile(vec(1, 0), ["Java", "Spring Boot", "PostgreSQL", "Docker", "Kubernetes"], 5)
    r = compute_score(c, OFFER)
    assert r["score"] == 100.0
    assert r["skills"]["missing_required"] == []


def test_unrelated_candidate_scores_zero():
    c = CandidateProfile(vec(0, 1), [], 0)  # cosinus 0 < floor
    assert compute_score(c, OFFER)["score"] == 0.0


def test_partial_skills_and_details():
    c = CandidateProfile(vec(1, 0), ["java", "springboot"], 3)  # alias + casse normalisés
    r = compute_score(c, OFFER)
    assert r["skills"]["matched_required"] == ["Java", "Spring Boot"]
    assert r["skills"]["missing_required"] == ["PostgreSQL", "Docker"]
    # (2 / (4 + 0.5)) = 0.4444
    assert r["skills"]["score"] == pytest.approx(0.4444, abs=1e-3)
    assert r["experience"]["score"] == 1.0
    # 100 * (0.6*1 + 0.3*0.4444 + 0.1*1) = 83.3
    assert r["score"] == pytest.approx(83.3, abs=0.1)


def test_experience_proportional():
    c = CandidateProfile(vec(1, 0), list(OFFER.required_skills), 1.5)
    assert compute_score(c, OFFER)["experience"]["score"] == 0.5


def test_weights_redistributed_when_components_absent():
    offer = OfferProfile(embedding=vec(1, 0), required_skills=[], nice_to_have_skills=[], min_years_experience=None)
    r = compute_score(CandidateProfile(vec(1, 0), [], None), offer)
    assert r["weights"] == {"semantic": 1.0}
    assert r["score"] == 100.0
    assert r["skills"]["score"] is None and r["experience"]["score"] is None


def test_dimension_mismatch():
    with pytest.raises(InvalidInputError):
        compute_score(CandidateProfile([1.0, 0.0, 0.0], [], None), OFFER)


def test_zero_vector_rejected():
    with pytest.raises(InvalidInputError):
        cosine_similarity([0.0, 0.0], [1.0, 0.0])


def test_score_is_monotonic_in_cosine():
    scores = [
        compute_score(CandidateProfile(vec(1, t), [], None), OfferProfile(vec(1, 0), [], [], None))["score"]
        for t in (2.0, 1.0, 0.5, 0.2, 0.0)
    ]
    assert scores == sorted(scores)
