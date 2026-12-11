"""Contrats d'API entre Spring Boot et le service ML (JSON en snake_case)."""
from pydantic import BaseModel, Field


# ---------------------------------------------------------------- compétences
class SkillOut(BaseModel):
    name: str
    category: str
    mentions: int
    # False : lue dans la section « Compétences » du CV mais absente du référentiel (catégorie « other »)
    known: bool = True


class SuggestSkillsRequest(BaseModel):
    text: str = Field(min_length=1, max_length=50_000)
    # Compétences déjà cochées dans le formulaire d'offre : exclues des suggestions
    exclude: list[str] = Field(default_factory=list)


class SuggestSkillsResponse(BaseModel):
    suggestions: list[SkillOut]


# ---------------------------------------------------------------- parsing CV
class ExperienceOut(BaseModel):
    job_title: str | None
    company_name: str | None
    start_date: str | None  # "YYYY" ou "YYYY-MM"
    end_date: str | None
    current: bool
    description: str | None


class EducationOut(BaseModel):
    degree: str | None
    institution: str | None
    start_year: int | None
    end_year: int | None


class ParsedCV(BaseModel):
    full_name: str | None
    email: str | None
    phone: str | None
    linkedin_url: str | None
    github_url: str | None
    education_level: str | None
    languages: list[str]
    years_experience: float
    skills: list[SkillOut]
    experiences: list[ExperienceOut] = Field(default_factory=list)
    educations: list[EducationOut] = Field(default_factory=list)
    sections_found: list[str]
    raw_text: str
    embedding: list[float] | None = None
    embedding_model: str | None = None
    warnings: list[str] = Field(default_factory=list)


# ---------------------------------------------------------------- embeddings
class EmbedRequest(BaseModel):
    text: str = Field(min_length=1, max_length=100_000)


class EmbedResponse(BaseModel):
    embedding: list[float]
    dimension: int
    model: str


# ---------------------------------------------------------------- scoring
class OfferIn(BaseModel):
    embedding: list[float] = Field(min_length=1)
    required_skills: list[str] = Field(default_factory=list)
    nice_to_have_skills: list[str] = Field(default_factory=list)
    min_years_experience: float | None = Field(default=None, ge=0)


class CandidateIn(BaseModel):
    embedding: list[float] = Field(min_length=1)
    skills: list[str] = Field(default_factory=list)
    years_experience: float | None = Field(default=None, ge=0)


class ScoreRequest(BaseModel):
    offer: OfferIn
    candidate: CandidateIn


class SemanticDetail(BaseModel):
    cosine_raw: float
    score: float


class SkillsDetail(BaseModel):
    score: float | None
    matched_required: list[str]
    missing_required: list[str]
    matched_nice_to_have: list[str]
    missing_nice_to_have: list[str]


class ExperienceDetail(BaseModel):
    score: float | None
    candidate_years: float | None
    required_years: float | None


class ScoreResponse(BaseModel):
    """Le corps complet est stocké tel quel dans Application.scoreDetails (jsonb)."""

    score: float
    semantic: SemanticDetail
    skills: SkillsDetail
    experience: ExperienceDetail
    weights: dict[str, float]


class BatchCandidateIn(CandidateIn):
    id: str  # identifiant de candidature côté Spring, renvoyé tel quel


class ScoreBatchRequest(BaseModel):
    offer: OfferIn
    candidates: list[BatchCandidateIn] = Field(min_length=1, max_length=500)


class BatchResult(ScoreResponse):
    id: str
    rank: int


class ScoreBatchResponse(BaseModel):
    results: list[BatchResult]  # triés par score décroissant
