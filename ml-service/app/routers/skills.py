"""POST /ml/suggest-skills : suggestions de compétences depuis un texte d'offre.

Suggestion uniquement : le recruteur accepte ou ignore, rien n'est ajouté automatiquement.
"""
from fastapi import APIRouter

from app.nlp.skill_extractor import get_skill_extractor
from app.schemas import SkillOut, SuggestSkillsRequest, SuggestSkillsResponse

router = APIRouter(tags=["skills"])


@router.post("/suggest-skills", response_model=SuggestSkillsResponse)
def suggest_skills(body: SuggestSkillsRequest) -> SuggestSkillsResponse:
    extractor = get_skill_extractor()
    excluded = {extractor.canonicalize(s).lower() for s in body.exclude}
    suggestions = [
        SkillOut(name=s.name, category=s.category, mentions=s.mentions)
        for s in extractor.extract(body.text)
        if s.name.lower() not in excluded
    ]
    return SuggestSkillsResponse(suggestions=suggestions)
