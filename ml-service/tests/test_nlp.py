from datetime import date

import pytest

from app.config import get_settings
from app.nlp.entity_extractor import EntityExtractor
from app.nlp.experience import estimate_years
from app.nlp.sections import split_sections
from app.nlp.skill_extractor import SkillExtractor


@pytest.fixture(scope="module")
def skills():
    return SkillExtractor(get_settings().skills_path)


def names(found):
    return {s.name for s in found}


# ----------------------------------------------------------------- compétences
def test_skills_basic(skills):
    found = names(skills.extract("Stack : Java, Spring Boot, PostgreSQL et Docker."))
    assert {"Java", "Spring Boot", "PostgreSQL", "Docker"} <= found


def test_longest_alias_wins(skills):
    found = names(skills.extract("Expérience avec Spring Boot."))
    assert "Spring Boot" in found
    assert "Spring Framework" not in found


def test_special_characters(skills):
    found = names(skills.extract("Langages : C++, C#, Node.js et .NET"))
    assert {"C++", "C#", "Node.js", ".NET"} <= found


def test_no_substring_false_positives(skills):
    # "javascript" ne doit pas aussi déclencher "Java" ; "reactive" ne doit pas déclencher React
    found = names(skills.extract("Je code en JavaScript, approche reactive."))
    assert "JavaScript" in found
    assert "Java" not in found and "React" not in found


def test_french_words_not_skills(skills):
    found = names(skills.extract("Une vue d'ensemble, un tableau de bord, express et rest."))
    assert found == set()


def test_alias_normalization(skills):
    assert "Spring Boot" in names(skills.extract("springboot et k8s"))
    assert skills.canonicalize("springboot") == "Spring Boot"
    assert skills.canonicalize("Unknown Tech") == "Unknown Tech"


def test_sentence_ending_dot(skills):
    assert "Java" in names(skills.extract("Je maîtrise Java."))


def test_mentions_counted_and_sorted(skills):
    found = skills.extract("Docker, Docker, Docker, Git")
    assert found[0].name == "Docker" and found[0].mentions == 3


# ----------------------------------------------------------------- sections
def test_sections_split(sample_cv):
    sections = split_sections(sample_cv)
    assert {"experience", "education", "skills", "languages", "summary"} <= set(sections)
    assert "TechCorp" in sections["experience"]
    assert "ENSIAS" not in sections["experience"]


@pytest.mark.parametrize("title,expected", [
    ("FORMATION & DIPLÔMES", "education"),
    ("Formation et diplômes", "education"),
    ("Diplômes et formations", "education"),
    ("FORMATION ACADÉMIQUE", "education"),
    ("Parcours universitaire", "education"),
    ("Études & Formations", "education"),
    ("02. Education", "education"),
    ("F O R M A T I O N", "education"),
    ("--- ÉDUCATION ---", "education"),
    ("Academic Background", "education"),
    ("EXPÉRIENCES PROFESSIONNELLES :", "experience"),
    ("Mes expériences", "experience"),
    ("Stages & Expériences", "experience"),
    ("Work History", "experience"),
    ("COMPÉTENCES TECHNIQUES", "skills"),
    ("Mes compétences", "skills"),
    ("Compétences informatiques", "skills"),
    ("Technologies & Outils", "skills"),
    ("Hard Skills", "skills"),
    ("Compétences linguistiques", "languages"),
    ("Langues", "languages"),
    ("Profil professionnel", "summary"),
    ("Loisirs et centres d'intérêt", "interests"),
    ("Coordonnées", "contact"),
])
def test_section_title_variants(title, expected):
    text = f"Jean Dupont\n{title}\ncontenu de la section\nsuite"
    assert expected in split_sections(text)


@pytest.mark.parametrize("line", [
    "Formation Docker certifiante - Udemy",
    "Formation en ligne sur Kubernetes",
    "Expérience avec Python et Django",
    "Compétences en gestion de projet agile et leadership d'équipe",
    "Python, Java, SQL",
    "Développeur de la plateforme de formation interne",
])
def test_content_lines_are_not_mistaken_for_titles(line):
    text = f"Expérience\n{line}\nautre ligne"
    sections = split_sections(text)
    assert set(sections) == {"experience"}
    assert line in sections["experience"]


def test_education_extracted_from_combined_title():
    text = (
        "Sara Alaoui\nFORMATION & DIPLÔMES\n"
        "2019 - 2021 Master en Génie Logiciel - ENSIAS, Rabat\n"
        "2016 - 2019 Licence en Informatique - Université Hassan II\n"
    )
    from app.nlp.structured import extract_educations
    educations = extract_educations(split_sections(text).get("education"))
    assert len(educations) == 2


# ----------------------------------------------------------------- expérience
def test_experience_from_date_ranges_excludes_education(sample_cv):
    sections = split_sections(sample_cv)
    # 2021-2023 (2) + 2023-présent ; fusion -> 2021..2026 = 5 (aujourd'hui fixé ci-dessous)
    years = estimate_years(sample_cv, sections, today=date(2026, 6, 1))
    assert years == 5.0  # les études 2016-2021 ne comptent pas


def test_experience_stated_wins_when_larger():
    text = "Profil\n10 ans d'expérience en Java\nExpérience\n2020 - 2022 Dev"
    assert estimate_years(text, split_sections(text), today=date(2026, 1, 1)) == 10.0


def test_overlapping_periods_not_double_counted():
    text = "Expérience\n2018 - 2022 Poste A\n2020 - 2023 Poste B"
    assert estimate_years(text, split_sections(text), today=date(2026, 1, 1)) == 5.0


def test_no_experience_is_zero():
    assert estimate_years("Étudiant en informatique", {}, today=date(2026, 1, 1)) == 0.0


# ----------------------------------------------------------------- entités
def test_entities(sample_cv):
    e = EntityExtractor("").extract(sample_cv)
    assert e.full_name == "Sarah Benali"
    assert e.email == "sarah.benali@example.com"
    assert e.phone == "+212 6 12 34 56 78"
    assert e.linkedin_url.endswith("linkedin.com/in/sarah-benali")
    assert e.github_url.endswith("github.com/sbenali")
    assert e.education_level == "Bac+5"
    assert {"Français", "Anglais", "Arabe"} <= set(e.languages)


def test_date_range_is_not_a_phone():
    e = EntityExtractor("").extract("Marie Curie\n2019 - 2022\nDéveloppeuse")
    assert e.phone is None


def test_name_heuristic_skips_titles():
    e = EntityExtractor("").extract("Curriculum Vitae\nDéveloppeur Java\nYoussef Alaoui\n")
    assert e.full_name == "Youssef Alaoui"


def test_non_it_skills_are_detected(skills):
    text = "Comptable : Excel, SAP, QuickBooks, gestion budgétaire, négociation, service client."
    assert {"Microsoft Excel", "SAP", "QuickBooks", "Gestion budgétaire", "Négociation",
            "Orientation client"} <= names(skills.extract(text))


def test_tableau_de_bord_is_not_the_bi_tool(skills):
    assert "Tableau Software" not in names(skills.extract("un tableau de bord mensuel"))


def test_literal_markdown_markers_are_removed_so_name_is_found():
    from app.text_extraction.extractor import clean_text
    text = clean_text("**GHITA DAOUDI**\nAnalyste | ghita@email.com\n**FORMATION & DIPLÔMES**\n• Master X — Université Y, 2019")
    assert text.startswith("GHITA DAOUDI")
    assert "education" in split_sections(text)
    from app.nlp.entity_extractor import get_entity_extractor
    assert get_entity_extractor().extract(text).full_name == "GHITA DAOUDI"
