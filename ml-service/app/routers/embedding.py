"""POST /ml/embed : texte libre (ex. description d'une offre) -> embedding."""
from fastapi import APIRouter

from app.embedding.encoder import get_encoder
from app.schemas import EmbedRequest, EmbedResponse

router = APIRouter(tags=["embedding"])


@router.post("/embed", response_model=EmbedResponse)
def embed(body: EmbedRequest) -> EmbedResponse:
    encoder = get_encoder()
    vector = encoder.embed(body.text)
    return EmbedResponse(embedding=vector, dimension=len(vector), model=encoder.name)
