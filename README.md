# TalentMatch

Plateforme de recrutement qui **classe automatiquement les candidatures** d'une offre par score de compatibilité. Le candidat dépose son CV, le service d'analyse en extrait compétences et expérience, et le score est expliqué en trois composantes (sens du CV, compétences, expérience). Le recruteur garde la décision finale.

Projet de fin d'année (PFA).

## Aperçu

| Connexion (Keycloak) | Offres |
|---|---|
| ![Connexion](docs/captures/connexion.png) | ![Offres](docs/captures/liste-offres.png) |

| Tableau de bord candidat | Candidatures classées (recruteur) |
|---|---|
| ![Tableau de bord candidat](docs/captures/tableau-bord-candidat.png) | ![Candidatures recruteur](docs/captures/candidatures-recruteur.png) |

Autres écrans : [vérification du CV](docs/captures/verification-cv.png) · [suivi des candidatures et détail du score](docs/captures/suivi-candidatures.png) · [changement de statut](docs/captures/changement-statut.png) · [demandes de rôle recruteur](docs/captures/demandes-recruteur.png) · [gestion des comptes](docs/captures/gestion-comptes.png) · [Swagger](docs/captures/swagger.png)

## Fonctionnalités

- **Candidat** : dépôt et vérification du CV, candidatures, suivi par statut, détail du score, offres recommandées.
- **Recruteur** : entreprise, publication d'offres, candidatures classées par score, changement de statut.
- **Administrateur** : gestion des comptes et des rôles, traitement des demandes de passage au rôle de recruteur.
- **Authentification** : Keycloak (e-mail/mot de passe, GitHub, Google, Microsoft).

## Score de matching

`score = 0,6 × sémantique + 0,3 × compétences + 0,1 × expérience` (note de 0 à 100). Si une composante est absente (ex. l'offre n'exige aucune compétence), son poids est redistribué sur les autres. Le détail est stocké avec chaque candidature.

## Architecture

![Architecture globale](docs/diagrammes/architecture-globale.png)

| Composant | Technologie |
|---|---|
| Frontend | Angular 22, Bootstrap 5, keycloak-js |
| Backend | Spring Boot 4.1, Java 26, Spring Security (resource server) |
| Service ML | Python, FastAPI, sentence-transformers |
| Base de données | PostgreSQL + pgvector |
| Authentification | Keycloak 26 |
| Déploiement | Docker Compose (7 conteneurs) |

Autres diagrammes dans [`docs/diagrammes`](docs/diagrammes) : modules du backend, modèle de données, pipeline d'analyse et de scoring, séquences (connexion, dépôt de CV, recalcul du score), états d'une candidature, cycle de vie du CV, cas d'utilisation, déploiement.

## Lancer le projet

Prérequis : Docker et Docker Compose.

```bash
git clone <url-du-depot>
cd talent-match
cp .env.example .env        # renseigner les valeurs (secrets, mots de passe)
docker compose up -d
```

| Service | URL |
|---|---|
| Application | http://localhost:4200 |
| API + Swagger | http://localhost:8080/swagger-ui.html |
| Keycloak (admin) | http://localhost:8081 |
| Service ML | http://localhost:8000/health |
| Courriels (Mailpit) | http://localhost:8025 |

**Jeu de démonstration** (optionnel) : comptes `admin@demo.ma`, `recruteur@demo.ma`, `candidat1@demo.ma`… Le mot de passe commun est `DEMO_PASSWORD` dans `.env`.

```bash
docker compose --profile demo run --rm demo-seed
```

> Ne versionnez jamais le fichier `.env`. Les secrets OAuth (GitHub, Google, Microsoft) se fournissent uniquement par variables d'environnement.

## Tests

```bash
cd backend && ./mvnw test      # 248 tests (JUnit, Mockito)
```

Le service ML a 114 tests pytest (`ml-service/tests`). Ils ne sont pas inclus dans l'image de production : copiez-les dans le conteneur avant de lancer `python -m pytest`. Il n'y a ni tests du frontend ni intégration continue pour l'instant.

## Évaluation du score (indicative)

Corpus de 21 CV et 10 offres annotés à la main (210 couples, un seul annotateur), comparaison de quatre variantes du score avec Spearman, précision@3 et NDCG@3. Les compétences portent l'essentiel du signal et la pondération sémantique de 0,6 est probablement trop élevée. Petit corpus : résultats indicatifs. Scripts dans [`evaluation/`](evaluation) (`pip install -r requirements.txt`).

## Choix techniques

- **Monolithe modulaire** plutôt que microservices : un seul service métier, plus simple à déployer et à tester ; seul le traitement des CV est séparé (Python).
- **Keycloak** gère les comptes, les mots de passe et les connexions GitHub/Google/Microsoft ; le backend ne fait que valider les jetons.
- **PostgreSQL + pgvector** : les embeddings des CV et des offres sont stockés avec les données métier.
- **Score explicable et validation humaine** : le candidat vérifie son CV avant de postuler, le recruteur décide.
- **Tolérance aux pannes** : si le service d'analyse est indisponible, le dépôt du CV est mis en attente puis retenté.

## API

Documentation interactive : http://localhost:8080/swagger-ui.html (36 points d'entrée). Lecture publique des offres ; le reste exige un jeton Keycloak, avec contrôle par rôle (`CANDIDATE`, `RECRUITER`, `ADMIN`).

## Structure du dépôt

```
backend/     API Spring Boot (un package par fonctionnalité)
frontend/    Application Angular
ml-service/  Service Python d'analyse et de scoring
docker/      Configuration Keycloak (realm sans secrets)
evaluation/  Scripts d'évaluation et de mesure
docs/        Captures d'écran et diagrammes
```

## Limites connues

Évaluation sur petit corpus ; pas d'OCR (les CV scannés ne sont pas lus) ; référentiel de compétences borné ; déploiement de démonstration, pas de production sécurisée.
