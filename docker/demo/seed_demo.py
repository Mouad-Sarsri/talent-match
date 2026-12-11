#!/usr/bin/env python3
"""Jeu de données de démonstration pour TalentMatch (profil Compose « demo »).

Ce que fait le script (idempotent : on peut le relancer sans créer de doublons) :
  1. Keycloak : crée 4 comptes de démo (admin, 2 recruteurs, 2 candidats) avec leur rôle,
     e-mail vérifié et le mot de passe DEMO_PASSWORD (lu dans .env, jamais écrit dans Git).
  2. Base métier : crée les lignes `users` correspondantes (même identifiant que le « sub » Keycloak),
     les profils, 2 entreprises et 8 offres d'emploi.

Les embeddings des offres ne sont pas calculés ici : les offres sont insérées sans embedding, et le job
du backend (OfferEmbeddingJob, toutes les 60 s) les vectorise via le service ML. Les recommandations
apparaissent donc environ une minute après le seed.

Les CV et les candidatures ne sont volontairement PAS pré-remplis : on les crée en direct pendant la
démo (dépôt d'un CV d'exemple de docs/demo/cv/, puis candidature), ce qui montre l'extraction ML.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

import psycopg

KC = os.environ.get("KEYCLOAK_URL", "http://keycloak:8080").rstrip("/")
REALM = os.environ.get("KEYCLOAK_REALM", "talent-match")
CLIENT_ID = os.environ.get("KEYCLOAK_BACKEND_CLIENT_ID", "talent-match-admin")
CLIENT_SECRET = os.environ["KEYCLOAK_BACKEND_CLIENT_SECRET"]
DEMO_PASSWORD = os.environ.get("DEMO_PASSWORD", "")
if len(DEMO_PASSWORD) < 8 or DEMO_PASSWORD == "changer":
    sys.exit("DEMO_PASSWORD doit être défini dans .env (8 caractères minimum, différent de « changer »).")
DB = dict(
    host=os.environ.get("DB_HOST", "db"),
    port=int(os.environ.get("DB_PORT", "5432")),
    dbname=os.environ["POSTGRES_DB"],
    user=os.environ["POSTGRES_USER"],
    password=os.environ["POSTGRES_PASSWORD"],
)

NS = uuid.UUID("6f1c2a3e-7b1d-4c55-9a0e-5a1d3c0de000")  # espace de noms fixe -> identifiants stables


def sid(*parts: str) -> uuid.UUID:
    return uuid.uuid5(NS, "/".join(parts))


# --------------------------------------------------------------------------- données
USERS = [
    # clé, e-mail, prénom, nom, rôle
    ("admin", "admin@demo.ma", "Nadia", "Benali", "ADMIN"),
    ("rec1", "recruteur@demo.ma", "Sara", "El Idrissi", "RECRUITER"),
    ("rec2", "recruteur2@demo.ma", "Youssef", "Tazi", "RECRUITER"),
    ("cand1", "candidat1@demo.ma", "Karim", "Alaoui", "CANDIDATE"),
    ("cand2", "candidat2@demo.ma", "Salma", "Berrada", "CANDIDATE"),
]

COMPANIES = {
    "techatlas": dict(
        name="TechAtlas Solutions",
        sector="Services numériques",
        website="https://techatlas.example",
        description="ESN casablancaise spécialisée dans le développement d'applications d'entreprise "
                    "(Java, Angular, cloud) pour des clients bancaires et industriels.",
        recruiter="rec1", position="Responsable recrutement",
    ),
    "datasahara": dict(
        name="DataSahara Analytics",
        sector="Data & Intelligence artificielle",
        website="https://datasahara.example",
        description="Cabinet rabatin de data science : modèles prédictifs, NLP et tableaux de bord "
                    "décisionnels pour le secteur public et la distribution.",
        recruiter="rec2", position="Talent acquisition manager",
    ),
}

# (clé, entreprise, titre, lieu, contrat, salaire min, max, expérience min, description, [(compétence, obligatoire)])
OFFERS = [
    ("java-spring", "techatlas", "Développeur Java / Spring Boot", "Casablanca", "CDI", 14000, 22000, 2,
     "Vous rejoignez l'équipe qui développe une plateforme de gestion bancaire. Vous concevez des API REST "
     "avec Spring Boot, écrivez des tests unitaires et d'intégration, et participez aux revues de code. "
     "Environnement : Java, Spring Boot, PostgreSQL, Docker, Git, méthodologie Agile.",
     [("Java", True), ("Spring Boot", True), ("PostgreSQL", True), ("REST API", True), ("Docker", False),
      ("Git", False), ("JUnit", False), ("Agile", False)]),
    ("angular-front", "techatlas", "Développeur Front-End Angular", "Casablanca", "CDI", 12000, 19000, 2,
     "Vous développez les interfaces web de nos applications métier avec Angular et TypeScript, en lien "
     "étroit avec les designers et les développeurs back-end. Vous veillez à la qualité (tests, accessibilité) "
     "et à la performance des écrans. Environnement : Angular, TypeScript, RxJS, Bootstrap, Git.",
     [("Angular", True), ("TypeScript", True), ("RxJS", False), ("Bootstrap", False), ("HTML", False),
      ("CSS", False), ("Git", False)]),
    ("devops", "techatlas", "Ingénieur DevOps", "Casablanca", "CDI", 18000, 28000, 3,
     "Vous industrialisez nos déploiements : pipelines CI/CD, conteneurisation, supervision et sécurité "
     "des environnements. Vous accompagnez les équipes de développement dans l'automatisation. "
     "Environnement : Docker, Kubernetes, Jenkins, GitLab CI, Linux, Terraform, Prometheus, Grafana.",
     [("Docker", True), ("Kubernetes", True), ("CI/CD", True), ("Linux", True), ("Jenkins", False),
      ("Terraform", False), ("Prometheus", False), ("Grafana", False)]),
    ("qa-auto", "techatlas", "Ingénieur QA / Automatisation des tests", "Casablanca", "CDD", 11000, 16000, 1,
     "Vous définissez la stratégie de test et automatisez les parcours fonctionnels des applications. "
     "Vous rédigez les plans de test, suivez les anomalies et produisez des rapports de qualité. "
     "Environnement : Selenium, Cypress, Postman, JUnit, Jira, Agile.",
     [("Selenium", True), ("Postman", True), ("Jira", False), ("Cypress", False), ("JUnit", False),
      ("Agile", False)]),
    ("stage-fullstack", "techatlas", "Stage PFE — Développeur Full-Stack", "Casablanca", "STAGE", None, None, 0,
     "Stage de fin d'études de 6 mois : vous participez à la conception et au développement d'une application "
     "web (Spring Boot côté serveur, Angular côté client), encadré par un ingénieur senior. "
     "Idéal pour un étudiant en informatique motivé, curieux de découvrir le métier.",
     [("Java", False), ("Spring Boot", False), ("Angular", False), ("SQL", False), ("Git", False)]),
    ("data-scientist", "datasahara", "Data Scientist — NLP", "Rabat", "CDI", 16000, 26000, 2,
     "Vous concevez des modèles de traitement du langage naturel (classification, extraction d'entités, "
     "similarité sémantique) et les mettez en production avec les data engineers. "
     "Environnement : Python, spaCy, scikit-learn, PyTorch, Hugging Face, Sentence Transformers, Git.",
     [("Python", True), ("NLP", True), ("Machine Learning", True), ("scikit-learn", False), ("spaCy", False),
      ("PyTorch", False), ("Hugging Face", False), ("Git", False)]),
    ("data-analyst", "datasahara", "Data Analyst — Power BI", "Rabat", "CDI", 11000, 17000, 1,
     "Vous construisez des tableaux de bord décisionnels pour nos clients, à partir de données issues de "
     "bases SQL et de fichiers Excel. Vous nettoyez, analysez et restituez les indicateurs clés aux équipes "
     "métier. Environnement : SQL, Power BI, Microsoft Excel, Python, Pandas.",
     [("SQL", True), ("Power BI", True), ("Microsoft Excel", True), ("Python", False), ("Pandas", False),
      ("Data Analysis", False)]),
    ("python-backend", "datasahara", "Développeur Python / FastAPI", "Télétravail", "FREELANCE", 9000, 15000, 2,
     "Mission de 4 mois : développement d'API FastAPI exposant nos modèles de machine learning, avec "
     "conteneurisation Docker et tests automatisés (Pytest). Environnement : Python, FastAPI, Docker, "
     "PostgreSQL, Pytest, Git.",
     [("Python", True), ("FastAPI", True), ("Docker", False), ("PostgreSQL", False), ("Pytest", False),
      ("Git", False)]),
]


# --------------------------------------------------------------------------- Keycloak
def http(method, url, data=None, headers=None, form=False):
    body = None
    h = dict(headers or {})
    if data is not None:
        if form:
            body = urllib.parse.urlencode(data).encode()
            h["Content-Type"] = "application/x-www-form-urlencoded"
        else:
            body = json.dumps(data).encode()
            h["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=body, headers=h, method=method)
    with urllib.request.urlopen(req, timeout=30) as resp:
        raw = resp.read()
        return resp.status, resp.headers, (json.loads(raw) if raw else None)


def admin_token() -> str:
    for attempt in range(1, 31):
        try:
            _, _, tok = http("POST", f"{KC}/realms/{REALM}/protocol/openid-connect/token",
                             {"grant_type": "client_credentials", "client_id": CLIENT_ID,
                              "client_secret": CLIENT_SECRET}, form=True)
            return tok["access_token"]
        except (urllib.error.URLError, ConnectionError, TimeoutError) as e:
            print(f"  Keycloak pas prêt ({e}), nouvel essai {attempt}/30…")
            time.sleep(4)
    sys.exit("Keycloak injoignable ou secret du client d'administration incorrect.")


def ensure_keycloak_user(token, key, email, first, last, role) -> uuid.UUID:
    auth = {"Authorization": f"Bearer {token}"}
    base = f"{KC}/admin/realms/{REALM}"
    _, _, found = http("GET", f"{base}/users?email={urllib.parse.quote(email)}&exact=true", headers=auth)
    if found:
        user_id = found[0]["id"]
        http("PUT", f"{base}/users/{user_id}", {"firstName": first, "lastName": last, "enabled": True,
                                                  "emailVerified": True, "requiredActions": []}, headers=auth)
    else:
        # identifiant imposé et stable : recréer le compte (ex. volume Keycloak réinitialisé) redonne le
        # même « sub », donc la ligne `users` de la base métier reste cohérente
        _, headers, _ = http("POST", f"{base}/users", {
            "id": str(sid("user", key)), "username": email, "email": email, "firstName": first, "lastName": last,
            "enabled": True, "emailVerified": True}, headers=auth)
        user_id = headers["Location"].rsplit("/", 1)[1]
    http("PUT", f"{base}/users/{user_id}/reset-password",
         {"type": "password", "value": DEMO_PASSWORD, "temporary": False}, headers=auth)
    _, _, role_repr = http("GET", f"{base}/roles/{role}", headers=auth)
    http("POST", f"{base}/users/{user_id}/role-mappings/realm", [role_repr], headers=auth)
    return uuid.UUID(user_id)


# --------------------------------------------------------------------------- base métier
def seed_database(ids: dict[str, uuid.UUID]):
    with psycopg.connect(**DB) as conn, conn.cursor() as cur:
        for key, email, first, last, role in USERS:
            uid = ids[key]
            cur.execute(
                """INSERT INTO users (id, email, role, first_name, last_name)
                   VALUES (%s, %s, %s, %s, %s)
                   ON CONFLICT (id) DO UPDATE SET email = EXCLUDED.email, role = EXCLUDED.role,
                       first_name = EXCLUDED.first_name, last_name = EXCLUDED.last_name, enabled = TRUE""",
                (uid, email, role, first, last))
            if role == "CANDIDATE":
                cur.execute(
                    """INSERT INTO candidate_profile (id, user_id, location) VALUES (%s, %s, %s)
                       ON CONFLICT (user_id) DO NOTHING""",
                    (sid("candidate", key), uid, "Casablanca" if key == "cand1" else "Rabat"))

        recruiter_ids: dict[str, uuid.UUID] = {}
        company_ids: dict[str, uuid.UUID] = {}
        for ckey, c in COMPANIES.items():
            cid = sid("company", ckey)
            company_ids[ckey] = cid
            cur.execute(
                """INSERT INTO company (id, name, description, sector, website) VALUES (%s, %s, %s, %s, %s)
                   ON CONFLICT (id) DO NOTHING""",
                (cid, c["name"], c["description"], c["sector"], c["website"]))
            rid = sid("recruiter", c["recruiter"])
            recruiter_ids[ckey] = rid
            cur.execute(
                """INSERT INTO recruiter_profile (id, user_id, company_id, position) VALUES (%s, %s, %s, %s)
                   ON CONFLICT (user_id) DO UPDATE SET company_id = EXCLUDED.company_id,
                       position = EXCLUDED.position""",
                (rid, ids[c["recruiter"]], cid, c["position"]))
            # l'identifiant du profil peut différer s'il existait déjà : on relit la valeur réelle
            cur.execute("SELECT id FROM recruiter_profile WHERE user_id = %s", (ids[c["recruiter"]],))
            recruiter_ids[ckey] = cur.fetchone()[0]

        for i, (key, ckey, title, loc, contract, smin, smax, exp, desc, skills) in enumerate(OFFERS):
            oid = sid("offer", key)
            cur.execute(
                """INSERT INTO job_offer (id, company_id, recruiter_id, title, description, location,
                       contract_type, salary_min, salary_max, min_years_experience, status, created_at, updated_at)
                   VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, 'OPEN',
                           now() - make_interval(hours => %s), now() - make_interval(hours => %s))
                   ON CONFLICT (id) DO NOTHING""",
                (oid, company_ids[ckey], recruiter_ids[ckey], title, desc, loc, contract, smin, smax, exp,
                 (len(OFFERS) - i) * 6, (len(OFFERS) - i) * 6))
            for name, mandatory in skills:
                cur.execute(
                    """INSERT INTO job_offer_skill (offer_id, skill_name, is_mandatory) VALUES (%s, %s, %s)
                       ON CONFLICT DO NOTHING""", (oid, name, mandatory))
        conn.commit()


def main():
    print("1/2 Keycloak : comptes de démo…")
    token = admin_token()
    ids = {}
    for key, email, first, last, role in USERS:
        ids[key] = ensure_keycloak_user(token, key, email, first, last, role)
        print(f"  {role:<9} {email}")
    print("2/2 Base métier : profils, entreprises, offres…")
    seed_database(ids)
    print(f"Terminé : {len(USERS)} comptes, {len(COMPANIES)} entreprises, {len(OFFERS)} offres.")
    print("Les offres seront vectorisées par le backend d'ici ~1 minute (OfferEmbeddingJob).")


if __name__ == "__main__":
    main()
