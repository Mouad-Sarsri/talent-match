-- =========================================================
-- Expériences professionnelles et formations d'un CV (F-CV-03 / F-CV-04).
-- Listes ordonnées (colonne position), supprimées avec le CV.
-- Dates partielles stockées en texte : 'YYYY' ou 'YYYY-MM' (un CV donne souvent seulement l'année).
-- =========================================================

CREATE TABLE cv_experience (
    cv_id         UUID         NOT NULL REFERENCES cv (id) ON DELETE CASCADE,
    position      INT          NOT NULL,
    job_title     VARCHAR(200),
    company_name  VARCHAR(200),
    start_date    VARCHAR(7)   CHECK (start_date ~ '^(19|20)[0-9]{2}(-(0[1-9]|1[0-2]))?$'),
    end_date      VARCHAR(7)   CHECK (end_date   ~ '^(19|20)[0-9]{2}(-(0[1-9]|1[0-2]))?$'),
    is_current    BOOLEAN      NOT NULL DEFAULT FALSE,
    description   TEXT,
    PRIMARY KEY (cv_id, position)
);

CREATE TABLE cv_education (
    cv_id        UUID         NOT NULL REFERENCES cv (id) ON DELETE CASCADE,
    position     INT          NOT NULL,
    degree       VARCHAR(200),
    institution  VARCHAR(200),
    start_year   INT          CHECK (start_year BETWEEN 1950 AND 2100),
    end_year     INT          CHECK (end_year BETWEEN 1950 AND 2100),
    PRIMARY KEY (cv_id, position)
);
