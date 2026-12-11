"""Configuration du service ML, lue depuis les variables d'environnement."""
import os
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent.parent


def _bool(name: str, default: bool) -> bool:
    return os.getenv(name, str(default)).strip().lower() in {"1", "true", "yes", "on"}


@dataclass(frozen=True)
class Settings:
    # --- Embeddings ---
    # "sentence-transformers" (production) ou "hashing" (tests / mode hors-ligne, sans modèle)
    embedding_backend: str
    embedding_model: str
    # Dimension attendue par la colonne pgvector vector(384)
    embedding_dim: int

    # --- NLP ---
    spacy_model: str  # chaîne vide = NER spaCy désactivé (heuristiques seules)
    skills_path: Path

    # --- Upload ---
    max_upload_bytes: int

    # --- Scoring : poids des 3 composantes (renormalisés si une composante est absente) ---
    weight_semantic: float
    weight_skills: float
    weight_experience: float
    # Calibration du cosinus : en dessous de `floor` -> 0, au-dessus de `ceil` -> 1
    cosine_floor: float
    cosine_ceil: float

    preload_models: bool


@lru_cache
def get_settings() -> Settings:
    return Settings(
        embedding_backend=os.getenv("EMBEDDING_BACKEND", "sentence-transformers"),
        embedding_model=os.getenv(
            "EMBEDDING_MODEL", "paraphrase-multilingual-MiniLM-L12-v2"
        ),
        embedding_dim=int(os.getenv("EMBEDDING_DIM", "384")),
        spacy_model=os.getenv("SPACY_MODEL_NAME", "fr_core_news_md"),
        skills_path=Path(os.getenv("SKILLS_PATH", BASE_DIR / "data" / "skills.json")),
        max_upload_bytes=int(os.getenv("MAX_UPLOAD_SIZE_MB", "5")) * 1024 * 1024,
        weight_semantic=float(os.getenv("WEIGHT_SEMANTIC", "0.6")),
        weight_skills=float(os.getenv("WEIGHT_SKILLS", "0.3")),
        weight_experience=float(os.getenv("WEIGHT_EXPERIENCE", "0.1")),
        cosine_floor=float(os.getenv("COSINE_FLOOR", "0.20")),
        cosine_ceil=float(os.getenv("COSINE_CEIL", "0.75")),
        preload_models=_bool("PRELOAD_MODELS", True),
    )
