-- =========================================================
-- Feature application. Doit passer après les migrations user, cv et offer.
-- =========================================================

CREATE TABLE application (
    id            UUID PRIMARY KEY,
    candidate_id  UUID         NOT NULL REFERENCES candidate_profile (id),
    offer_id      UUID         NOT NULL REFERENCES job_offer (id),
    cv_id         UUID         NOT NULL REFERENCES cv (id),
    status        VARCHAR(20)  NOT NULL DEFAULT 'SUBMITTED'
                  CHECK (status IN ('SUBMITTED', 'VIEWED', 'INTERVIEW', 'REJECTED', 'ACCEPTED')),
    matching_score DOUBLE PRECISION CHECK (matching_score BETWEEN 0 AND 100),
    score_details JSONB,
    scored_at     TIMESTAMPTZ,
    applied_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- cahier §7.2 : une seule candidature par candidat et par offre
    CONSTRAINT uq_application_candidate_offer UNIQUE (candidate_id, offer_id)
);

-- liste du recruteur : candidatures d'une offre triées par score
CREATE INDEX idx_application_offer_score ON application (offer_id, matching_score DESC NULLS LAST);
CREATE INDEX idx_application_candidate   ON application (candidate_id, applied_at DESC);
-- file d'attente du job de scoring
CREATE INDEX idx_application_unscored    ON application (applied_at) WHERE matching_score IS NULL;
