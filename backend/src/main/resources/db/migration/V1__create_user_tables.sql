-- =========================================================
-- Feature user : utilisateurs (identité Keycloak) et profils métier
-- Première migration : doit passer avant celle de la feature cv (qui référence candidate_profile).
-- =========================================================

CREATE TABLE users (
    id          UUID PRIMARY KEY,                -- = claim "sub" du token Keycloak
    email       VARCHAR(255) NOT NULL,
    role        VARCHAR(20)  NOT NULL CHECK (role IN ('CANDIDATE', 'RECRUITER', 'ADMIN')),
    first_name  VARCHAR(100),
    last_name   VARCHAR(100),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_users_email ON users (lower(email));

CREATE TABLE candidate_profile (
    id                   UUID PRIMARY KEY,
    user_id              UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    phone                VARCHAR(30),
    location             VARCHAR(150),
    years_of_experience  DOUBLE PRECISION,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE recruiter_profile (
    id          UUID PRIMARY KEY,
    user_id     UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    -- la clé étrangère vers company sera ajoutée par la migration de la feature company
    company_id  UUID,
    position    VARCHAR(150),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
