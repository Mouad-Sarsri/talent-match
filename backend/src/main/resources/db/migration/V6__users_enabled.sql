-- Miroir local de l'état « compte activé » (source de vérité : Keycloak). Lu par DisabledAccountFilter
-- pour refuser tout de suite les tokens d'un compte désactivé par un administrateur.
ALTER TABLE users ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;
