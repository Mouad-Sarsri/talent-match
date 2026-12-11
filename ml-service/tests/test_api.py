def test_health(client):
    r = client.get("/health")
    assert r.status_code == 200 and r.json()["status"] == "UP"


def test_parse_cv_txt(client, sample_cv):
    r = client.post("/ml/parse-cv", files={"file": ("cv.txt", sample_cv.encode(), "text/plain")})
    assert r.status_code == 200, r.text
    body = r.json()
    assert body["full_name"] == "Sarah Benali"
    assert body["email"] == "sarah.benali@example.com"
    assert {s["name"] for s in body["skills"]} >= {"Java", "Spring Boot", "Angular", "Keycloak", "Docker"}
    assert body["years_experience"] >= 4
    assert len(body["embedding"]) == 384
    assert body["embedding_model"] == "hashing"
    assert "experience" in body["sections_found"]


def test_parse_cv_without_embedding(client, sample_cv):
    r = client.post(
        "/ml/parse-cv?include_embedding=false",
        files={"file": ("cv.txt", sample_cv.encode(), "text/plain")},
    )
    assert r.status_code == 200 and r.json()["embedding"] is None


def test_parse_cv_unsupported_format(client):
    r = client.post("/ml/parse-cv", files={"file": ("cv.png", b"x" * 100, "image/png")})
    assert r.status_code == 415 and r.json()["code"] == "UNSUPPORTED_FORMAT"


def test_parse_cv_empty(client):
    r = client.post("/ml/parse-cv", files={"file": ("cv.txt", b"  ", "text/plain")})
    assert r.status_code == 422 and r.json()["code"] == "EMPTY_DOCUMENT"


def test_embed(client):
    r = client.post("/ml/embed", json={"text": "Offre développeur Java Spring Boot"})
    assert r.status_code == 200
    assert r.json()["dimension"] == 384 and len(r.json()["embedding"]) == 384


def test_embed_validation(client):
    assert client.post("/ml/embed", json={"text": ""}).status_code == 422


def test_suggest_skills_excludes_selected(client):
    r = client.post(
        "/ml/suggest-skills",
        json={
            "text": "Vous maîtrisez Java, Spring Boot et déployez sur Kubernetes avec Docker.",
            "exclude": ["java", "springboot"],
        },
    )
    names = {s["name"] for s in r.json()["suggestions"]}
    assert names == {"Kubernetes", "Docker"}


def test_score_end_to_end_ranking(client, sample_cv):
    """Parse un CV réel, embedde une offre, puis classe deux candidats."""
    cv = client.post("/ml/parse-cv", files={"file": ("cv.txt", sample_cv.encode(), "text/plain")}).json()
    offer_text = "Développeur Java Spring Boot PostgreSQL Docker, API REST, Angular, 3 ans d'expérience"
    offer_emb = client.post("/ml/embed", json={"text": offer_text}).json()["embedding"]
    other_emb = client.post(
        "/ml/embed", json={"text": "Chef de cuisine pâtissier restaurant gastronomique"}
    ).json()["embedding"]

    r = client.post(
        "/ml/score-batch",
        json={
            "offer": {
                "embedding": offer_emb,
                "required_skills": ["Java", "Spring Boot", "PostgreSQL", "Docker"],
                "min_years_experience": 3,
            },
            "candidates": [
                {"id": "app-2", "embedding": other_emb, "skills": [], "years_experience": 1},
                {
                    "id": "app-1",
                    "embedding": cv["embedding"],
                    "skills": [s["name"] for s in cv["skills"]],
                    "years_experience": cv["years_experience"],
                },
            ],
        },
    )
    assert r.status_code == 200, r.text
    results = r.json()["results"]
    assert [x["id"] for x in results] == ["app-1", "app-2"]
    assert [x["rank"] for x in results] == [1, 2]
    # Le backend "hashing" a une sémantique faible : on vérifie l'écart, pas une valeur absolue
    assert results[0]["score"] > results[1]["score"] + 30
    assert results[0]["skills"]["missing_required"] == []


def test_score_dimension_mismatch_returns_422(client):
    r = client.post(
        "/ml/score",
        json={"offer": {"embedding": [1, 0, 0]}, "candidate": {"embedding": [1, 0]}},
    )
    assert r.status_code == 422 and r.json()["code"] == "INVALID_INPUT"


def test_parse_cv_returns_structured_experiences_and_educations(client, sample_cv):
    body = client.post(
        "/ml/parse-cv?include_embedding=false",
        files={"file": ("cv.txt", sample_cv.encode(), "text/plain")},
    ).json()
    first, second = body["experiences"]
    assert first["job_title"] == "Développeuse Backend" and first["start_date"] == "2021-01"
    assert second["company_name"] == "StartUp SA" and second["current"] is True
    [edu] = body["educations"]
    assert edu["institution"] == "ENSIAS" and edu["end_year"] == 2021


NURSE_CV = """Amina El Idrissi
Infirmière diplômée d'État
amina.elidrissi@example.com | +212 6 11 22 33 44

Expérience professionnelle
Infirmière - Clinique Al Madina, Casablanca
2019 - présent
Soins infirmiers, suivi des patients en service d'urgences.

Formation
Diplôme d'infirmier - ISPITS Casablanca
2016 - 2019

Compétences
Soins infirmiers, Gestion des urgences, Éducation thérapeutique
Logiciels : Excel (avancé), DPI Hospitalier
"""


def test_parse_cv_reads_unknown_skills_from_the_skills_section(client):
    r = client.post("/ml/parse-cv?include_embedding=false", files={"file": ("cv.txt", NURSE_CV.encode(), "text/plain")})
    assert r.status_code == 200, r.text
    skills = {s["name"]: s for s in r.json()["skills"]}

    assert {"Soins infirmiers", "Gestion des urgences", "Éducation thérapeutique", "DPI Hospitalier"} <= set(skills)
    assert skills["Gestion des urgences"]["known"] is False
    assert skills["Gestion des urgences"]["category"] == "other"
    assert skills["Soins infirmiers"]["mentions"] >= 2  # compté aussi dans l'expérience
    assert skills["Microsoft Excel"]["known"] is True  # « Excel (avancé) » : niveau retiré, nom canonique


def test_parse_cv_known_skills_are_flagged_known(client, sample_cv):
    r = client.post("/ml/parse-cv?include_embedding=false", files={"file": ("cv.txt", sample_cv.encode(), "text/plain")})
    skills = {s["name"]: s for s in r.json()["skills"]}

    assert skills["Java"]["known"] is True
    assert "Java" in skills and len([n for n in skills if n.lower() == "java"]) == 1  # pas de doublon


def test_parse_cv_uses_extra_vocabulary(client):
    cv = "Karim Alaoui\nkarim@example.com\n\nExpérience\nAgent logistique - Transco\n2020 - 2023\nGestion de stock et préparation de commandes.\n"
    r = client.post(
        "/ml/parse-cv?include_embedding=false",
        files={"file": ("cv.txt", cv.encode(), "text/plain")},
        data={"extra_skills": "Gestion de stock\nPréparation de commandes\nSoudure"},
    )
    names = {s["name"] for s in r.json()["skills"]}

    assert names == {"Gestion de stock", "Préparation de commandes"}


def test_parse_cv_education_found_without_section_title(client):
    cv = (
        "Sarah Benali\nsarah@example.com\nMON PARCOURS\n"
        "2019 - 2021 Master en Génie Logiciel - ENSIAS, Rabat\n"
        "EXPÉRIENCE\n2021 - 2023 Développeur chez TechCorp\nJava, Spring Boot\n"
    )
    r = client.post("/ml/parse-cv?include_embedding=false", files={"file": ("cv.txt", cv.encode(), "text/plain")})
    body = r.json()
    assert [e["degree"] for e in body["educations"]] == ["Master en Génie Logiciel"]
    assert any("déduites du contenu" in w for w in body["warnings"])


def test_parse_cv_no_education_at_all_warns(client):
    cv = "Sarah Benali\nsarah@example.com\nEXPÉRIENCE\n2021 - 2023 Développeur chez TechCorp\n"
    r = client.post("/ml/parse-cv?include_embedding=false", files={"file": ("cv.txt", cv.encode(), "text/plain")})
    body = r.json()
    assert body["educations"] == []
    assert any("Aucune formation détectée" in w for w in body["warnings"])
