-- =========================================================
-- Feature company. Doit passer APRÈS la migration user (V1) qui crée recruiter_profile.
-- =========================================================

CREATE TABLE company (
    id           UUID PRIMARY KEY,
    name         VARCHAR(150) NOT NULL,
    description  TEXT,
    sector       VARCHAR(100),
    website      VARCHAR(255),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- nom d'entreprise unique sans tenir compte de la casse
CREATE UNIQUE INDEX uq_company_name ON company (lower(name));

-- recruiter_profile.company_id existe depuis la migration user, sans clé étrangère : on l'ajoute ici.
-- ON DELETE SET NULL : si une entreprise est supprimée à la main, les recruteurs ne sont pas supprimés.
ALTER TABLE recruiter_profile
    ADD CONSTRAINT fk_recruiter_company FOREIGN KEY (company_id) REFERENCES company (id) ON DELETE SET NULL;
