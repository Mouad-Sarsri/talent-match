"""Extraction « ouverte » des compétences : ce que le candidat a écrit dans sa section
« Compétences », qu'il figure ou non dans le référentiel `skills.json`.

Pourquoi : le référentiel ne couvrira jamais tous les métiers. Un CV d'infirmière ou de
comptable liste « Soins palliatifs », « Consolidation comptable »... que le dictionnaire ne
connaît pas. On les lit donc tels qu'écrits dans la section dédiée, avec des règles de nettoyage
prudentes (le candidat relit et corrige de toute façon).

Limite assumée : seules les compétences d'une section « Compétences » identifiée sont lues ;
une compétence citée seulement dans le corps d'une expérience reste invisible si elle n'est
pas dans le référentiel (ni dans le vocabulaire des offres, voir `SkillExtractor.extract`).
"""
import re
from dataclasses import dataclass

MAX_OPEN_SKILLS = 40
MAX_LENGTH = 50
MAX_WORDS = 5

_BULLETS = "•·▪●○◦■□►➢✓✔*->–—"
_LEVEL_WORDS = (
    r"débutant|intermédiaire|avancé|confirmé|expert|bon|moyen|courant|natif|notions?|maîtrise|"
    r"beginner|intermediate|advanced|proficient|fluent|basic|native|good|average"
)
_LEVEL_ONLY = re.compile(
    rf"^(?:{_LEVEL_WORDS}|\d+\s*/\s*\d+|\d+\s*%|\d+\s*ans?|[★☆●○▮▯\s]+)$", re.IGNORECASE
)
_PAREN_LEVEL = re.compile(
    rf"\s*\((?:[^)]*\b(?:{_LEVEL_WORDS}|\d+\s*ans?)\b[^)]*|\d+\s*/\s*\d+|\d+\s*%)\)\s*$", re.IGNORECASE
)
_TRAILING_LEVEL = re.compile(
    rf"\s*[-–—:]\s*(?:{_LEVEL_WORDS})\s*$|\s+\d+\s*/\s*\d+\s*$|\s+\d+\s*%\s*$|\s+[★☆]+\s*$", re.IGNORECASE
)
_SPLIT = re.compile(r"\s*[,;|•·▪●]\s*|\t+|\s{3,}")
_LABEL = re.compile(r"^([^:]{2,40}):\s*(.+)$")
_NOISE = re.compile(r"@|https?://|www\.|linkedin\.com|github\.com|\+?\d[\d\s().-]{7,}", re.IGNORECASE)
_STOP = {
    "etc", "etc.", "...", "…", "autres", "autre", "divers", "et autres", "compétences", "skills",
    "techniques", "technique", "outils", "tools", "langues", "languages", "logiciels", "soft skills",
    "hard skills", "savoir-être", "savoir-faire", "non", "oui", "n/a",
}
# « Langues : Arabe (natif), Français… » : les langues ne sont pas des compétences métier,
# elles sont déjà lues par ailleurs (champ « languages »).
_LANGUAGE_LABELS = {"langue", "langues", "language", "languages", "langues étrangères", "compétences linguistiques"}
_LEADING_JOIN = re.compile(r"^(?:et|and|&)\s+", re.IGNORECASE)


@dataclass(frozen=True)
class ListedSkill:
    name: str


def _clean(item: str) -> str | None:
    item = item.strip().strip(_BULLETS + " \t")
    item = _LEADING_JOIN.sub("", item)
    for _ in range(2):  # un niveau entre parenthèses puis un éventuel « - avancé »
        item = _PAREN_LEVEL.sub("", item)
        item = _TRAILING_LEVEL.sub("", item)
    item = item.strip(" \t.:;-–—_/\\\"'«»")
    if not item or item.lower() in _STOP or _LEVEL_ONLY.match(item):
        return None
    if not (2 <= len(item) <= MAX_LENGTH) or len(item.split()) > MAX_WORDS:
        return None
    letters = sum(c.isalpha() for c in item)
    if letters < 2 or letters / len(item) < 0.3 or _NOISE.search(item):
        return None
    if item.endswith(".") or re.search(r"\b(19|20)\d{2}\b", item):  # phrase ou date : pas une compétence
        return None
    return item


def _items_of_line(line: str) -> list[str]:
    line = line.strip().lstrip(_BULLETS + " \t").strip()
    if not line:
        return []
    label = _LABEL.match(line)
    if label:
        if label.group(1).strip().lower() in _LANGUAGE_LABELS:
            return []
        right = label.group(2).strip()
        # « Excel : avancé » : le libellé est la compétence ; « Langages : Java, Python » : la liste est à droite
        line = label.group(1) if _LEVEL_ONLY.match(right) else right
    return [p for p in _SPLIT.split(line) if p and p.strip()]


def extract_listed_skills(skills_section: str | None) -> list[str]:
    """Noms de compétences lus dans le texte de la section « Compétences », dans l'ordre, sans doublon."""
    if not skills_section:
        return []
    seen: dict[str, str] = {}
    for line in skills_section.splitlines():
        for raw in _items_of_line(line):
            name = _clean(raw)
            if name and name.lower() not in seen:
                seen[name.lower()] = name
            if len(seen) >= MAX_OPEN_SKILLS:
                return list(seen.values())
    return list(seen.values())
