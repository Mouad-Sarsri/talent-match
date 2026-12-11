-- =========================================================
-- Feature cv : table cv + compétences extraites
-- Suppose l'existence de la table candidate_profile (V1) et active l'extension pgvector.
-- =========================================================

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE cv (
    id                UUID PRIMARY KEY,
    candidate_id      UUID         NOT NULL REFERENCES candidate_profile (id) ON DELETE CASCADE,

    -- fichier
    file_name         VARCHAR(255) NOT NULL,
    file_size         BIGINT       NOT NULL,
    storage_key       VARCHAR(512) NOT NULL,

    -- suivi de l'analyse : PENDING (service ML indisponible, relancé), DONE, FAILED
    parsing_status    VARCHAR(20)  NOT NULL CHECK (parsing_status IN ('PENDING', 'DONE', 'FAILED')),
    parsing_attempts  INT          NOT NULL DEFAULT 0,
    last_attempt_at   TIMESTAMPTZ,
    parsing_error     TEXT,

    -- résultat de l'analyse (NULL tant que l'analyse n'est pas faite)
    raw_text          TEXT,
    embedding         vector(384),
    embedding_model   VARCHAR(100),
    full_name         VARCHAR(255),
    email             VARCHAR(255),
    phone             VARCHAR(30),
    linkedin_url      VARCHAR(255),
    github_url        VARCHAR(255),
    education_level   VARCHAR(50),
    languages         JSONB        NOT NULL DEFAULT '[]'::jsonb,
    years_experience  DOUBLE PRECISION,
    warnings          JSONB        NOT NULL DEFAULT '[]'::jsonb,

    -- une seule version « courante » par candidat (garantie par l'index partiel ci-dessous)
    is_current        BOOLEAN      NOT NULL DEFAULT FALSE,
    uploaded_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    parsed_at         TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_cv_one_current_per_candidate ON cv (candidate_id) WHERE is_current;
CREATE INDEX idx_cv_candidate_uploaded ON cv (candidate_id, uploaded_at DESC);
-- accélère la recherche du job de relance
CREATE INDEX idx_cv_pending ON cv (uploaded_at) WHERE parsing_status = 'PENDING';

CREATE TABLE cv_skill (
    cv_id       UUID         NOT NULL REFERENCES cv (id) ON DELETE CASCADE,
    skill_name  VARCHAR(100) NOT NULL,
    category    VARCHAR(50),
    mentions    INT          NOT NULL DEFAULT 0,
    source      VARCHAR(20)  NOT NULL CHECK (source IN ('EXTRACTED', 'MANUAL')),
    PRIMARY KEY (cv_id, skill_name)
);
