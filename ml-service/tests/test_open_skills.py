from app.nlp.open_skills import MAX_OPEN_SKILLS, extract_listed_skills
from app.nlp.skill_extractor import SkillExtractor, get_skill_extractor


def test_comma_and_bullet_lists_are_split():
    section = "Soins infirmiers, Gestion des urgences; Hygiène hospitalière\n• Éducation thérapeutique\n- Dossier patient"
    assert extract_listed_skills(section) == [
        "Soins infirmiers", "Gestion des urgences", "Hygiène hospitalière",
        "Éducation thérapeutique", "Dossier patient",
    ]


def test_category_label_is_dropped_and_list_kept():
    assert extract_listed_skills("Logiciels comptables : Sage, QuickBooks, Excel") == ["Sage", "QuickBooks", "Excel"]


def test_levels_are_removed_from_the_name():
    section = "Excel (avancé)\nAnglais - courant\nPhotoshop 4/5\nNégociation : expert\nSQL (5 ans)"
    assert extract_listed_skills(section) == ["Excel", "Anglais", "Photoshop", "Négociation", "SQL"]


def test_slash_inside_a_name_is_kept():
    assert extract_listed_skills("CI/CD, HTML/CSS") == ["CI/CD", "HTML/CSS"]


def test_noise_is_rejected():
    section = ("etc.\nsarah@example.com\n+212 6 12 34 56 78\nhttps://github.com/x\n"
               "Diplômée depuis 2019 de l'université.\nUne phrase très longue qui décrit en détail ce que je sais faire ici\n"
               "Gestion de caisse")
    assert extract_listed_skills(section) == ["Gestion de caisse"]


def test_duplicates_ignored_case_insensitively_and_cap_applied():
    assert extract_listed_skills("Excel, excel, EXCEL") == ["Excel"]
    many = ", ".join(f"Compétence{chr(97 + i % 26)}{chr(97 + i // 26)}" for i in range(200))
    assert len(extract_listed_skills(many)) == MAX_OPEN_SKILLS


def test_missing_section_gives_nothing():
    assert extract_listed_skills(None) == []
    assert extract_listed_skills("") == []


def test_extra_vocabulary_is_recognised_in_body_text(tmp_path):
    path = tmp_path / "skills.json"
    path.write_text('{"Java": {"category": "language", "aliases": []}}', encoding="utf-8")
    extractor = SkillExtractor(path)
    text = "J'ai pratiqué la Gestion de caisse et Java. Aussi le soutien scolaire."

    found = {s.name: s for s in extractor.extract(text, extra=["gestion de caisse", "Soutien scolaire", "Java", "x"])}

    assert set(found) == {"Java", "gestion de caisse", "Soutien scolaire"}
    assert found["gestion de caisse"].category == "other"
    assert found["Java"].category == "language"  # le référentiel garde la priorité


def test_extra_vocabulary_respects_word_boundaries(tmp_path):
    path = tmp_path / "skills.json"
    path.write_text("{}", encoding="utf-8")
    extractor = SkillExtractor(path)

    assert extractor.extract("la caisseenregistreuse", extra=["caisse"]) == []


def test_default_extractor_unchanged_without_extra():
    names = {s.name for s in get_skill_extractor().extract("Java et Docker")}
    assert names == {"Java", "Docker"}


def test_language_line_in_skills_section_is_not_a_skill():
    section = "• Expertises : SOC, pentest, ISO 27001\n• Langues : Arabe (langue maternelle), Français (courant), Anglais (professionnel)."
    assert extract_listed_skills(section) == ["SOC", "pentest", "ISO 27001"]
