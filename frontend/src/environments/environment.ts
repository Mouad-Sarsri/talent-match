/** Valeurs de développement. En build Docker, ce fichier est régénéré par scripts/set-env.mjs. */
export const environment = {
  /** URL de base de l'API, suffixe /api compris. */
  apiBaseUrl: 'http://localhost:8080/api',
  keycloak: {
    url: 'http://localhost:8081',
    realm: 'talent-match',
    clientId: 'talent-match-frontend',
  },
};
