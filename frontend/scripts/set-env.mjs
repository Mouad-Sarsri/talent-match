// Génère src/environments/environment.ts à partir des variables d'environnement, quand elles sont définies
// (build Docker : API_BASE_URL, KEYCLOAK_URL, KEYCLOAK_REALM, KEYCLOAK_CLIENT_ID).
// Sans variable, le fichier versionné (valeurs de développement) est laissé tel quel.
import { writeFileSync } from 'node:fs';

const { API_BASE_URL, KEYCLOAK_URL, KEYCLOAK_REALM, KEYCLOAK_CLIENT_ID } = process.env;

if (API_BASE_URL || KEYCLOAK_URL || KEYCLOAK_REALM || KEYCLOAK_CLIENT_ID) {
  const content = `// Fichier généré par scripts/set-env.mjs : ne pas modifier à la main.
export const environment = {
  apiBaseUrl: ${JSON.stringify(API_BASE_URL ?? 'http://localhost:8080/api')},
  keycloak: {
    url: ${JSON.stringify(KEYCLOAK_URL ?? 'http://localhost:8081')},
    realm: ${JSON.stringify(KEYCLOAK_REALM ?? 'talent-match')},
    clientId: ${JSON.stringify(KEYCLOAK_CLIENT_ID ?? 'talent-match-frontend')},
  },
};
`;
  writeFileSync(new URL('../src/environments/environment.ts', import.meta.url), content);
  console.log('environment.ts généré depuis les variables d\'environnement');
}
