# =========================================================
# Service ML — Python / FastAPI
# Image unique (pas de multi-stage : les dépendances ML
# volumineuses n'ont pas besoin d'être séparées d'un stage de build)
# =========================================================

FROM python:3.12-slim

WORKDIR /app

# curl nécessaire pour le healthcheck défini dans docker-compose.yml
RUN apt-get update && apt-get install -y --no-install-recommends \
    curl \
    && rm -rf /var/lib/apt/lists/*

# Copier uniquement requirements.txt d'abord pour profiter du cache Docker
COPY requirements.txt .
RUN pip install --no-cache-dir --upgrade pip \
    && pip install --no-cache-dir -r requirements.txt

# Télécharger le modèle spaCy à la construction de l'image plutôt qu'à
# chaque démarrage du conteneur (évite un téléchargement réseau au runtime)
ARG SPACY_MODEL_NAME=fr_core_news_md
RUN python -m spacy download ${SPACY_MODEL_NAME}

# Idem pour le modèle d'embeddings (~470 Mo) : téléchargé au build, stocké dans un
# dossier lisible par l'utilisateur non-root, donc aucun accès réseau au runtime.
ARG EMBEDDING_MODEL=paraphrase-multilingual-MiniLM-L12-v2
ENV HF_HOME=/opt/hf-cache
RUN python -c "from sentence_transformers import SentenceTransformer; SentenceTransformer('${EMBEDDING_MODEL}')" \
    && chmod -R a+rX /opt/hf-cache

# Copier le code applicatif
COPY app ./app
COPY data ./data

# Utilisateur non-root
RUN useradd --create-home appuser
USER appuser

EXPOSE 8000

HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=10 \
  CMD curl -f http://localhost:8000/health || exit 1

# Le rechargement automatique (--reload) est activé uniquement en profil
# de développement via une variable d'environnement lue par le script de lancement
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
