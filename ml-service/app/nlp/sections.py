"""Découpage d'un CV en sections (expérience, formation, compétences...) par titres.

Sert surtout à ne pas confondre les dates d'études avec des années d'expérience.
"""
import re
import unicodedata

SECTION_ALIASES = {
    "experience": [
        "expérience professionnelle", "expériences professionnelles", "expérience",
        "expériences", "parcours professionnel", "work experience",
        "professional experience", "experience", "employment history", "stages",
        "historique professionnel", "work history", "career history", "professional background",
        "emplois", "internships", "stages et expériences",
    ],
    "education": [
        "formation", "formations", "éducation", "education", "parcours académique",
        "diplômes", "études", "formation académique", "formation et diplômes",
        "diplômes et formations", "études et formations", "cursus", "cursus universitaire",
        "parcours scolaire", "parcours universitaire", "parcours de formation", "scolarité",
        "formation initiale", "academic background", "academic qualifications",
        "educational background", "qualifications", "studies", "degrees",
    ],
    "skills": [
        "compétences", "compétences techniques", "skills", "technical skills",
        "compétences clés", "compétences informatiques", "hard skills", "soft skills",
        "technologies", "outils", "expertise", "savoir-faire", "connaissances techniques",
        "technologies et outils", "key skills", "core skills",
    ],
    "projects": ["projets", "projects", "projets personnels", "projets académiques",
                 "réalisations", "projets réalisés"],
    "languages": ["langues", "languages", "compétences linguistiques", "langues étrangères"],
    "certifications": ["certifications", "certificats", "attestations", "formations complémentaires",
                       "licenses and certifications"],
    "summary": ["profil", "résumé", "summary", "à propos", "about", "objectif",
                "profil professionnel", "résumé professionnel", "professional summary",
                "about me", "objectif professionnel", "présentation"],
    "interests": ["centres d'intérêt", "centres d’intérêt", "loisirs", "interests", "hobbies",
                  "centres d'intérêts", "loisirs et centres d'intérêt", "vie associative",
                  "activités extra-professionnelles", "volunteering"],
    "contact": ["contact", "coordonnées", "informations personnelles", "personal information",
                "personal details"],
}


def _fold(text: str) -> str:
    """Minuscules, sans accents, apostrophes normalisées : « DIPLÔMES » -> « diplomes »."""
    decomposed = unicodedata.normalize("NFKD", text.lower().replace("’", "'"))
    return "".join(c for c in decomposed if not unicodedata.combining(c))


_ALIAS_TO_SECTION = {
    _fold(alias): section for section, aliases in SECTION_ALIASES.items() for alias in aliases
}

# Mots qui, seuls, désignent une section. Servent à reconnaître les titres composés
# (« Formation & Diplômes », « Mes compétences techniques ») sans lister toutes les combinaisons.
_KEYWORDS = {
    "education": {"formation", "formations", "education", "etudes", "diplomes", "diplome", "cursus",
                  "scolarite", "studies", "degrees", "qualifications"},
    "experience": {"experience", "experiences", "stages", "stage", "emplois", "internships",
                   "employment"},
    "skills": {"competences", "skills", "technologies", "outils", "expertise", "connaissances"},
    "projects": {"projets", "projects", "realisations"},
    "languages": {"langues", "languages"},
    "certifications": {"certifications", "certificats", "attestations"},
    "summary": {"profil", "resume", "summary", "objectif", "presentation", "about"},
    "interests": {"loisirs", "interests", "hobbies", "interets"},
    "contact": {"contact", "coordonnees"},
}
_KEYWORD_TO_SECTION = {w: sec for sec, words in _KEYWORDS.items() for w in words}

# Mots neutres qui peuvent accompagner un mot-clé dans un titre.
_QUALIFIERS = {
    "mes", "mon", "ma", "vos", "my", "the", "de", "des", "du", "la", "le", "les", "en", "of", "and",
    "et", "d", "l", "professionnelle", "professionnelles", "professionnel", "professionnels",
    "techniques", "technique", "cles", "cle", "principales", "informatiques", "informatique",
    "personnels", "personnelles", "complementaires", "supplementaires", "academique", "academiques",
    "universitaire", "scolaire", "initiale", "professional", "technical", "key", "core", "work",
    "additional", "personal", "academic", "relevant", "pertinentes", "pertinents", "diverses",
    "extra", "associative", "associatives", "me", "info", "details",
}

_PART_SPLIT = re.compile(r"\s*(?:&|/|\||\+|,|;|\s[-–—]\s|\bet\b|\band\b)\s*")
_NUMBERING = re.compile(r"^(?:\d{1,2}|[ivx]{1,4})\s*[.)\]:\-–]\s*")
_SPACED_LETTERS = re.compile(r"^(?:\w ){3,}\w$")
_EDGES = re.compile(r"[\s:\-–—•*#_=.>|\[\](){}]+$|^[\s\-–—•*#_=.>|\[\](){}]+")
_MAX_HEADER_CHARS = 60
_MAX_HEADER_WORDS = 8


def _part_section(part: str) -> str | None:
    """Section d'un fragment de titre (« formation académique », « mes compétences »)."""
    part = _EDGES.sub("", part)
    if not part:
        return None
    direct = _ALIAS_TO_SECTION.get(part)
    if direct:
        return direct
    words = [w for w in re.split(r"[^a-z0-9]+", part) if w]
    sections = {_KEYWORD_TO_SECTION[w] for w in words if w in _KEYWORD_TO_SECTION}
    others = [w for w in words if w not in _KEYWORD_TO_SECTION]
    # Tous les mots doivent être connus : « Formation Docker » n'est pas un titre.
    if len(sections) == 1 and all(w in _QUALIFIERS for w in others):
        return next(iter(sections))
    return None


def _header_of(line: str) -> str | None:
    stripped = line.strip()
    if not stripped or len(stripped) > _MAX_HEADER_CHARS:
        return None
    text = _EDGES.sub("", _fold(stripped))
    text = _NUMBERING.sub("", text)
    if _SPACED_LETTERS.match(text):  # « F O R M A T I O N »
        text = text.replace(" ", "")
    if len(text.split()) > _MAX_HEADER_WORDS:
        return None
    # Titre simple ou composé (« formation & diplomes ») : chaque fragment doit être une section,
    # le premier fragment décide.
    parts = [p for p in _PART_SPLIT.split(text) if p.strip()]
    if not parts:
        return None
    found = [_part_section(p) for p in parts]
    if any(f is None for f in found):
        return None
    return found[0]


def split_sections(text: str) -> dict[str, str]:
    """Retourne {section: texte}. Le contenu avant le premier titre est sous 'header'."""
    sections: dict[str, list[str]] = {"header": []}
    current = "header"
    for line in text.split("\n"):
        header = _header_of(line)
        if header:
            current = header
            sections.setdefault(current, [])
            continue
        sections[current].append(line)
    return {name: "\n".join(lines).strip() for name, lines in sections.items() if lines}
