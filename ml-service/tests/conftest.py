"""Les tests tournent hors-ligne : backend d'embeddings par hachage, spaCy désactivé.
Les variables doivent être posées AVANT l'import de l'application."""
import os

os.environ["EMBEDDING_BACKEND"] = "hashing"
os.environ["SPACY_MODEL_NAME"] = ""
os.environ["PRELOAD_MODELS"] = "false"

import pytest
from fastapi.testclient import TestClient

from app.main import app

SAMPLE_CV = """Sarah Benali
Développeuse Full Stack
sarah.benali@example.com | +212 6 12 34 56 78
linkedin.com/in/sarah-benali | github.com/sbenali

Profil
Ingénieure passionnée avec 4 ans d'expérience en développement web.

Expérience professionnelle
Développeuse Backend - TechCorp, Casablanca
Jan 2021 - Mars 2023
Développement d'APIs REST avec Spring Boot et PostgreSQL, conteneurisation Docker, CI/CD avec GitHub Actions.

Développeuse Full Stack - StartUp SA
2023 - présent
Application Angular et TypeScript, authentification Keycloak (OAuth2), tests avec JUnit.

Formation
Diplôme d'ingénieur en informatique - ENSIAS
2016 - 2021

Compétences
Java, Spring Boot, Angular, TypeScript, PostgreSQL, Docker, Git, Scrum

Langues
Français, Anglais, Arabe
"""


@pytest.fixture(scope="session")
def client():
    with TestClient(app) as c:
        yield c


@pytest.fixture
def sample_cv() -> str:
    return SAMPLE_CV
