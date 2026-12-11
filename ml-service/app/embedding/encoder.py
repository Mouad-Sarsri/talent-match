"""Génération des embeddings (vecteurs de 384 dimensions, normalisés L2).

Deux backends :
  - `sentence-transformers` (production) : paraphrase-multilingual-MiniLM-L12-v2,
    multilingue (FR/EN) -> les CV français et les offres anglaises restent comparables ;
  - `hashing` (tests / hors-ligne) : vecteur déterministe par hachage des mots, sans
    modèle à télécharger. Qualité sémantique faible : jamais en production.

Les documents longs sont découpés en blocs : le modèle ne lit qu'un nombre limité de
tokens (~128) et tronquerait silencieusement la fin d'un CV. L'embedding du document
est la moyenne normalisée des embeddings de ses blocs.
"""
import hashlib
import re
from abc import ABC, abstractmethod
from functools import lru_cache

import numpy as np

from app.config import get_settings
from app.errors import InvalidInputError

CHUNK_WORDS = 120
CHUNK_OVERLAP = 20
MAX_CHUNKS = 30


class Encoder(ABC):
    name: str
    dim: int

    @abstractmethod
    def _encode_batch(self, chunks: list[str]) -> np.ndarray:
        """Retourne une matrice (n, dim) de vecteurs normalisés."""

    def embed(self, text: str) -> list[float]:
        chunks = chunk_text(text)
        if not chunks:
            raise InvalidInputError("Texte vide : impossible de calculer un embedding.")
        vectors = self._encode_batch(chunks)
        mean = vectors.mean(axis=0)
        norm = np.linalg.norm(mean)
        if norm == 0:
            raise InvalidInputError("Texte sans contenu exploitable pour l'embedding.")
        return (mean / norm).astype(float).tolist()


class SentenceTransformerEncoder(Encoder):
    def __init__(self, model_name: str):
        from sentence_transformers import SentenceTransformer

        self.name = model_name
        self._model = SentenceTransformer(model_name)
        self.dim = int(self._model.get_sentence_embedding_dimension())

    def _encode_batch(self, chunks: list[str]) -> np.ndarray:
        return self._model.encode(
            chunks, normalize_embeddings=True, convert_to_numpy=True, batch_size=16
        )


class HashingEncoder(Encoder):
    name = "hashing"

    def __init__(self, dim: int = 384):
        self.dim = dim

    def _encode_batch(self, chunks: list[str]) -> np.ndarray:
        return np.vstack([self._encode_one(c) for c in chunks])

    def _encode_one(self, text: str) -> np.ndarray:
        tokens = re.findall(r"\w+", text.lower())
        features = tokens + [f"{a}_{b}" for a, b in zip(tokens, tokens[1:])]
        vec = np.zeros(self.dim, dtype=np.float32)
        for feature in features:
            h = int.from_bytes(hashlib.blake2b(feature.encode(), digest_size=8).digest(), "big")
            vec[h % self.dim] += 1.0 if (h >> 63) & 1 else -1.0
        norm = np.linalg.norm(vec)
        return vec / norm if norm else vec


def chunk_text(text: str) -> list[str]:
    words = text.split()
    if not words:
        return []
    if len(words) <= CHUNK_WORDS:
        return [" ".join(words)]
    step = CHUNK_WORDS - CHUNK_OVERLAP
    chunks = [
        " ".join(words[i : i + CHUNK_WORDS]) for i in range(0, len(words), step)
    ]
    return chunks[:MAX_CHUNKS]


@lru_cache
def get_encoder() -> Encoder:
    settings = get_settings()
    if settings.embedding_backend == "hashing":
        return HashingEncoder(settings.embedding_dim)
    return SentenceTransformerEncoder(settings.embedding_model)
