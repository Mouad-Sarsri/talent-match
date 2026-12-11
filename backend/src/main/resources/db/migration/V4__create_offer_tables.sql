-- =========================================================
-- Feature offer. Doit passer APRÈS la migration company (V3) et l'extension vector (V2).
-- =========================================================

CREATE TABLE job_offer (
    id                    UUID PRIMARY KEY,
    company_id            UUID         NOT NULL REFERENCES company (id),
    recruiter_id          UUID         NOT NULL REFERENCES recruiter_profile (id),
    title                 VARCHAR(200) NOT NULL,
    description           TEXT         NOT NULL,
    location              VARCHAR(150),
    contract_type         VARCHAR(20)  NOT NULL
                          CHECK (contract_type IN ('CDI', 'CDD', 'STAGE', 'ALTERNANCE', 'FREELANCE')),
    salary_min            INTEGER CHECK (salary_min >= 0),
    salary_max            INTEGER CHECK (salary_max >= 0),
    min_years_experience  INTEGER CHECK (min_years_experience BETWEEN 0 AND 60),
    status                VARCHAR(20)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED')),
    embedding             vector(384),            -- null tant que le service ML n'a pas répondu
    embedding_model       VARCHAR(100),
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_offer_salary_range CHECK (salary_min IS NULL OR salary_max IS NULL OR salary_min <= salary_max)
);

CREATE INDEX idx_job_offer_status_created ON job_offer (status, created_at DESC);
CREATE INDEX idx_job_offer_company        ON job_offer (company_id);
CREATE INDEX idx_job_offer_recruiter      ON job_offer (recruiter_id);
-- file d'attente du job de vectorisation
CREATE INDEX idx_job_offer_missing_embedding ON job_offer (created_at) WHERE embedding IS NULL AND status = 'OPEN';

CREATE TABLE job_offer_skill (
    offer_id      UUID         NOT NULL REFERENCES job_offer (id) ON DELETE CASCADE,
    skill_name    VARCHAR(100) NOT NULL,
    is_mandatory  BOOLEAN      NOT NULL DEFAULT FALSE,
    PRIMARY KEY (offer_id, skill_name)
);
