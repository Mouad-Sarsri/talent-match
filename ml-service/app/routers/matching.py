"""POST /ml/score et /ml/score-batch : calcul du score candidat <-> offre."""
from fastapi import APIRouter

from app.scoring.scorer import CandidateProfile, OfferProfile, compute_score
from app.schemas import (
    BatchResult,
    OfferIn,
    ScoreBatchRequest,
    ScoreBatchResponse,
    ScoreRequest,
    ScoreResponse,
)

router = APIRouter(tags=["matching"])


def _offer(o: OfferIn) -> OfferProfile:
    return OfferProfile(
        embedding=o.embedding,
        required_skills=o.required_skills,
        nice_to_have_skills=o.nice_to_have_skills,
        min_years_experience=o.min_years_experience,
    )


@router.post("/score", response_model=ScoreResponse)
def score(body: ScoreRequest) -> dict:
    candidate = CandidateProfile(
        embedding=body.candidate.embedding,
        skills=body.candidate.skills,
        years_experience=body.candidate.years_experience,
    )
    return compute_score(candidate, _offer(body.offer))


@router.post("/score-batch", response_model=ScoreBatchResponse)
def score_batch(body: ScoreBatchRequest) -> ScoreBatchResponse:
    """Un seul appel pour classer toutes les candidatures d'une offre."""
    offer = _offer(body.offer)
    results = []
    for c in body.candidates:
        detail = compute_score(
            CandidateProfile(embedding=c.embedding, skills=c.skills, years_experience=c.years_experience),
            offer,
        )
        results.append((c.id, detail))
    results.sort(key=lambda r: r[1]["score"], reverse=True)
    return ScoreBatchResponse(
        results=[BatchResult(id=cid, rank=i + 1, **detail) for i, (cid, detail) in enumerate(results)]
    )
