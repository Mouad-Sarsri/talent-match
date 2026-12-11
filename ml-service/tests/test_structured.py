from app.nlp.structured import extract_educations, extract_experiences, parse_date


def test_parse_date_variants():
    assert parse_date("2021") == "2021"
    assert parse_date("03/2021") == "2021-03"
    assert parse_date("mars 2021") == "2021-03"
    assert parse_date("Sept. 2020") == "2020-09"
    assert parse_date("n'importe quoi") is None


def test_experience_single_line_header_with_current_job():
    text = "Développeur Java – Acme Maroc (mars 2021 – présent)\n• API REST Spring Boot\n• CI/CD"
    [e] = extract_experiences(text)
    assert (e.job_title, e.company_name) == ("Développeur Java", "Acme Maroc")
    assert e.start_date == "2021-03" and e.end_date is None and e.current is True
    assert "Spring Boot" in e.description


def test_experience_pipe_format_and_two_entries_do_not_mix_descriptions():
    text = (
        "Stagiaire Data | Orange | 06/2020 – 09/2020\n- Analyse SQL\n\n"
        "Développeur | Acme | 2021 – 2023\n- Java"
    )
    first, second = extract_experiences(text)
    assert first.job_title == "Stagiaire Data" and first.company_name == "Orange"
    assert first.end_date == "2020-09" and "Java" not in first.description
    assert second.start_date == "2021" and second.description == "Java"


def test_experience_dates_after_title_lines():
    text = "Technicien support\nMaroc Telecom\n2018 – 2019\n• Assistance niveau 2"
    [e] = extract_experiences(text)
    assert (e.job_title, e.company_name) == ("Technicien support", "Maroc Telecom")
    assert e.start_date == "2018" and e.end_date == "2019"


def test_experience_dates_before_title_lines():
    text = "2018 – 2019\nTechnicien support\nMaroc Telecom\n• Assistance niveau 2"
    [e] = extract_experiences(text)
    assert (e.job_title, e.company_name) == ("Technicien support", "Maroc Telecom")


def test_experience_non_it_profile():
    text = "Comptable – Cabinet Alami (2015 – 2020)\n• Tenue de la comptabilité clients"
    [e] = extract_experiences(text)
    assert (e.job_title, e.company_name) == ("Comptable", "Cabinet Alami")


def test_no_dates_no_entries():
    assert extract_experiences("Du texte sans aucune période.") == []
    assert extract_experiences(None) == [] and extract_experiences("") == []


def test_education_formats():
    text = (
        "Master Génie Logiciel – ENSA Marrakech\n2019 – 2021\n"
        "Licence en informatique, Université Cadi Ayyad, 2016 – 2019\n"
        "Baccalauréat sciences mathématiques – Lycée Ibn Sina – 2016"
    )
    master, licence, bac = extract_educations(text)
    assert (master.degree, master.institution) == ("Master Génie Logiciel", "ENSA Marrakech")
    assert (master.start_year, master.end_year) == (2019, 2021)
    assert (licence.degree, licence.institution) == ("Licence en informatique", "Université Cadi Ayyad")
    assert bac.degree.startswith("Baccalauréat") and bac.end_year == 2016 and bac.start_year is None


def test_education_empty():
    assert extract_educations(None) == []


# ------------------------------------------------- repli : formations sans titre de section
from app.nlp.sections import split_sections as _split  # noqa: E402
from app.nlp.structured import extract_educations_by_content  # noqa: E402


def _by_content(text):
    jobs = _split(text)
    return extract_educations_by_content(text, [jobs.get("experience"), jobs.get("projects")])


def test_fallback_finds_education_under_unknown_title():
    text = (
        "Sara Alaoui\nMON PARCOURS\n"
        "2019 - 2021 Master en Génie Logiciel - ENSIAS, Rabat\n"
        "2016 - 2019 Licence en Informatique - Université Hassan II\n"
        "EXPÉRIENCE\n2021 - 2023 Ingénieur logiciel chez TechCorp\n"
    )
    entries = _by_content(text)
    assert [(e.degree, e.end_year) for e in entries] == [
        ("Master en Génie Logiciel", 2021), ("Licence en Informatique", 2019)]
    assert entries[0].institution == "ENSIAS"


def test_fallback_handles_one_value_per_line():
    text = "Sara\nMON PARCOURS\nMaster en Génie Logiciel\nENSIAS Rabat\n2019 - 2021\n"
    entries = _by_content(text)
    assert len(entries) == 1 and entries[0].degree == "Master en Génie Logiciel"


def test_fallback_does_not_turn_jobs_into_degrees():
    text = (
        "Sara\nEXPÉRIENCE\n2021 - 2023 Ingénieur logiciel chez TechCorp\n"
        "Formation des juniors en Java\nCOMPÉTENCES\nPython, Docker\n"
    )
    assert _by_content(text) == []


def test_fallback_keeps_degree_found_inside_experience_only_with_an_institution():
    text = "Sara\nEXPÉRIENCE\n2021 - 2023 Développeur chez TechCorp\nMaster MIAGE, Université Paris Dauphine, 2019\n"
    entries = _by_content(text)
    assert len(entries) == 1 and entries[0].institution == "Université Paris Dauphine"


# ------------------------------------------- formations en lignes à puce, une année en fin de ligne
def test_education_bullets_with_single_year():
    section = (
        "• Diplôme d'Ingénieur Génie des Procédés — Université Ibn Tofail, Kénitra, 2017\n"
        "• DUT Génie Chimique — Université Ibn Zohr, Agadir, 2016"
    )
    entries = extract_educations(section)
    assert [(e.degree, e.institution, e.end_year) for e in entries] == [
        ("Diplôme d'Ingénieur Génie des Procédés", "Université Ibn Tofail", 2017),
        ("DUT Génie Chimique", "Université Ibn Zohr", 2016),
    ]


def test_education_bullet_without_degree_or_school_is_not_an_entry():
    assert extract_educations("• Participation à un hackathon en 2019") == []
