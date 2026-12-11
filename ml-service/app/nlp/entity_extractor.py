"""Extraction des informations d'identité et de profil : nom, e-mail, téléphone,
liens, niveau d'études, langues.

E-mail, téléphone et liens : expressions régulières (formats très réguliers).
Nom : NER spaCy (entité PER) si le modèle est disponible, sinon heuristique sur les
premières lignes. Dans tous les cas, le candidat valide/corrige ces champs dans
l'interface : l'extraction est une aide, pas une vérité.
"""
import re
from dataclasses import dataclass, field
from functools import lru_cache

from app.config import get_settings

_EMAIL = re.compile(r"[\w.+-]+@[\w-]+(?:\.[\w-]+)+")
_PHONE = re.compile(r"(?:\+|00)?\d[\d\s.\-()]{7,}\d")
_LINKEDIN = re.compile(r"(?:https?://)?(?:[\w]+\.)?linkedin\.com/[\w\-/%.]+", re.IGNORECASE)
_GITHUB = re.compile(r"(?:https?://)?(?:www\.)?github\.com/[\w\-.]+", re.IGNORECASE)

_NAME_TOKEN = re.compile(r"^[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ'’\-]*$")
_NOT_A_NAME = {
    "curriculum", "vitae", "cv", "resume", "résumé", "profil", "profile", "développeur",
    "developpeur", "developer", "ingénieur", "ingenieur", "engineer", "stagiaire",
    "étudiant", "etudiant", "full", "stack", "backend", "frontend", "contact",
}

_EDUCATION_LEVELS = [  # du plus élevé au plus bas
    ("Doctorat", r"doctorat|ph\.?d"),
    ("Bac+5", r"master|mast[èe]re|ing[ée]nieur|bac\s*\+\s*5|\bm2\b|\bm1\b"),
    ("Bac+3", r"licence|bachelor|bac\s*\+\s*3|\bl3\b"),
    ("Bac+2", r"\bdut\b|\bbts\b|\bdeug\b|bac\s*\+\s*2|cycle pr[ée]paratoire|\bcpge\b"),
    ("Bac", r"baccalaur[ée]at|\bbac\b"),
]

_LANGUAGES = {
    "Français": r"fran[çc]ais|french",
    "Anglais": r"anglais|english",
    "Arabe": r"arabe|arabic",
    "Espagnol": r"espagnol|spanish",
    "Allemand": r"allemand|german",
}


@dataclass
class ExtractedEntities:
    full_name: str | None = None
    email: str | None = None
    phone: str | None = None
    linkedin_url: str | None = None
    github_url: str | None = None
    education_level: str | None = None
    languages: list[str] = field(default_factory=list)


class EntityExtractor:
    def __init__(self, spacy_model: str):
        self._nlp = None
        if spacy_model:
            try:
                import spacy

                self._nlp = spacy.load(spacy_model, disable=["parser", "lemmatizer"])
            except Exception:  # spaCy ou modèle absent : on retombe sur l'heuristique
                self._nlp = None

    @property
    def spacy_enabled(self) -> bool:
        return self._nlp is not None

    def extract(self, text: str) -> ExtractedEntities:
        lowered = text.lower()
        return ExtractedEntities(
            full_name=self._name(text),
            email=_first(_EMAIL, text),
            phone=self._phone(text),
            linkedin_url=_first(_LINKEDIN, text),
            github_url=_first(_GITHUB, text),
            education_level=next(
                (label for label, rx in _EDUCATION_LEVELS if re.search(rx, lowered)), None
            ),
            languages=[
                lang for lang, rx in _LANGUAGES.items() if re.search(rx, lowered)
            ],
        )

    # -- nom ---------------------------------------------------------------
    def _name(self, text: str) -> str | None:
        head = "\n".join(text.split("\n")[:10])
        if self._nlp is not None:
            for ent in self._nlp(head[:500]).ents:
                if ent.label_ in {"PER", "PERSON"} and _looks_like_name(ent.text):
                    return ent.text.strip()
        for line in head.split("\n"):
            if _looks_like_name(line):
                return line.strip()
        return None

    # -- téléphone ---------------------------------------------------------
    @staticmethod
    def _phone(text: str) -> str | None:
        for match in _PHONE.finditer(text):
            candidate = match.group(0).strip()
            digits = re.sub(r"\D", "", candidate)
            if 9 <= len(digits) <= 15 and not re.fullmatch(r"(19|20)\d{2}\D+(19|20)\d{2}", candidate):
                return candidate
        return None


def _first(pattern: re.Pattern, text: str) -> str | None:
    m = pattern.search(text)
    return m.group(0).rstrip(".,;)") if m else None


def _looks_like_name(line: str) -> bool:
    tokens = line.strip().split()
    if not 2 <= len(tokens) <= 4:
        return False
    if any(t.lower().strip(".,:") in _NOT_A_NAME for t in tokens):
        return False
    return all(_NAME_TOKEN.match(t) for t in tokens)


@lru_cache
def get_entity_extractor() -> EntityExtractor:
    return EntityExtractor(get_settings().spacy_model)
