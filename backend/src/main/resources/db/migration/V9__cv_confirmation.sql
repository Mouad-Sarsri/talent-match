-- Le candidat doit vérifier l'extraction de son CV avant de postuler (D022).
ALTER TABLE cv ADD COLUMN confirmed_at TIMESTAMPTZ;

-- CV déjà analysés avant cette règle : considérés comme vérifiés, pour ne pas bloquer les candidatures existantes.
UPDATE cv SET confirmed_at = parsed_at WHERE parsing_status = 'DONE';
