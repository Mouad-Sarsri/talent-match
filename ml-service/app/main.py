"""Point d'entrée du service ML (FastAPI)."""
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.config import get_settings
from app.embedding.encoder import get_encoder
from app.errors import MlServiceError
from app.nlp.entity_extractor import get_entity_extractor
from app.nlp.skill_extractor import get_skill_extractor
from app.routers import cv, embedding, matching, skills


@asynccontextmanager
async def lifespan(_: FastAPI):
    # Charge les modèles au démarrage : la première requête n'attend pas 10-20 s
    if get_settings().preload_models:
        get_skill_extractor()
        get_entity_extractor()
        get_encoder()
    yield


app = FastAPI(
    title="Talent Match — Service ML",
    version="1.0.0",
    description="Parsing de CV, embeddings, suggestion de compétences et scoring candidat/offre.",
    lifespan=lifespan,
)

app.include_router(cv.router, prefix="/ml")
app.include_router(embedding.router, prefix="/ml")
app.include_router(matching.router, prefix="/ml")
app.include_router(skills.router, prefix="/ml")


@app.exception_handler(MlServiceError)
async def ml_error_handler(_: Request, exc: MlServiceError) -> JSONResponse:
    return JSONResponse(
        status_code=exc.status_code, content={"code": exc.code, "detail": exc.message}
    )


@app.get("/health", tags=["health"])
def health() -> dict:
    """Utilisé par le healthcheck Docker. Ne déclenche aucun chargement de modèle."""
    settings = get_settings()
    return {
        "status": "UP",
        "embedding_backend": settings.embedding_backend,
        "embedding_model": settings.embedding_model,
        "embedding_dim": settings.embedding_dim,
        "models_loaded": get_encoder.cache_info().currsize > 0,
    }
