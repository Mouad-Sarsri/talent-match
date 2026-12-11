-- =========================================================
-- Demandes de passage candidat → recruteur (feature recruiterrequest). Doit passer après la migration user.
-- =========================================================

CREATE TABLE recruiter_request (
    id             UUID PRIMARY KEY,
    user_id        UUID         NOT NULL REFERENCES users (id),
    email          VARCHAR(255) NOT NULL,
    company_name   VARCHAR(120) NOT NULL,
    job_title      VARCHAR(120) NOT NULL,
    company_website VARCHAR(255),
    status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    reviewed_by    UUID,         -- pas de clé étrangère : un administrateur n'a pas forcément de ligne dans users ; null = approbation automatique
    review_note    VARCHAR(500),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    reviewed_at    TIMESTAMPTZ
);

-- une seule demande en attente par utilisateur, même si deux requêtes arrivent en même temps
CREATE UNIQUE INDEX uq_recruiter_request_pending ON recruiter_request (user_id) WHERE status = 'PENDING';
CREATE INDEX idx_recruiter_request_status ON recruiter_request (status, created_at DESC);
