"""Extraction de compétences par dictionnaire (référentiel `data/skills.json`).

Choix assumé : approche déterministe (dictionnaire + alias) plutôt qu'un modèle NER
entraîné. Elle est explicable, rapide, sans données d'entraînement, et suffisante
pour un référentiel technique borné. Le même module sert pour le CV et pour la
suggestion de compétences sur une offre.
"""
import json
import re
from collections.abc import Iterable
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

from app.config import get_settings

MAX_EXTRA = 2000


@dataclass(frozen=True)
class DetectedSkill:
    name: str
    category: str
    mentions: int
    # False : compétence lue dans la section « Compétences » du CV mais absente du référentiel
    known: bool = True


class SkillExtractor:
    def __init__(self, skills_path: Path):
        data = json.loads(Path(skills_path).read_text(encoding="utf-8"))
        self._category: dict[str, str] = {}
        self._alias_to_name: dict[str, str] = {}

        for name, info in data.items():
            self._category[name] = info.get("category", "other")
            for alias in {name.lower(), *(a.lower() for a in info.get("aliases", []))}:
                self._alias_to_name[alias] = name

        # Alias les plus longs d'abord : "spring boot" doit gagner contre "spring"
        aliases = sorted(self._alias_to_name, key=len, reverse=True)
        alternation = "|".join(re.escape(a) for a in aliases)
        # Bornes de mot adaptées aux noms techniques : "c++", "c#", ".net", "node.js".
        # Un point final de phrase ("... Java.") n'empêche pas la correspondance.
        self._pattern = re.compile(
            rf"(?<![\w+#.])({alternation})(?![\w+#]|\.\w)", re.IGNORECASE
        )

    @property
    def known_skills(self) -> list[str]:
        return sorted(self._category)

    def canonicalize(self, skill: str) -> str:
        """Ramène un nom saisi librement à son nom canonique ('springboot' -> 'Spring Boot').
        Un nom inconnu est conservé tel quel (comparaison insensible à la casse ailleurs)."""
        key = skill.strip().lower()
        return self._alias_to_name.get(key, skill.strip())

    def extract(self, text: str, extra: Iterable[str] = ()) -> list[DetectedSkill]:
        """Compétences du référentiel trouvées dans le texte.

        `extra` : vocabulaire complémentaire fourni par l'appelant (ex. compétences saisies par les
        recruteurs dans leurs offres). Une entrée déjà connue du référentiel est ignorée ; les autres
        sont reconnues comme le reste, avec la catégorie « other ».
        """
        counts: dict[str, int] = {}
        for match in self._pattern.finditer(text):
            name = self._alias_to_name[match.group(1).lower()]
            counts[name] = counts.get(name, 0) + 1

        found = [
            DetectedSkill(name=n, category=self._category[n], mentions=c)
            for n, c in counts.items()
        ]
        found.extend(self._extract_extra(text, extra, taken={s.name.lower() for s in found}))
        return sorted(found, key=lambda s: (-s.mentions, s.name.lower()))

    def _extract_extra(self, text: str, extra: Iterable[str], taken: set[str]) -> list[DetectedSkill]:
        names: dict[str, str] = {}
        for raw in extra:
            name = raw.strip()
            key = name.lower()
            if 2 <= len(name) <= 60 and key not in self._alias_to_name and key not in taken:
                names.setdefault(key, name)
            if len(names) >= MAX_EXTRA:
                break
        if not names:
            return []
        alternation = "|".join(re.escape(n) for n in sorted(names, key=len, reverse=True))
        pattern = re.compile(rf"(?<![\w+#.])({alternation})(?![\w+#]|\.\w)", re.IGNORECASE)
        counts: dict[str, int] = {}
        for match in pattern.finditer(text):
            key = match.group(1).lower()
            counts[key] = counts.get(key, 0) + 1
        return [DetectedSkill(name=names[k], category="other", mentions=c) for k, c in counts.items()]


@lru_cache
def get_skill_extractor() -> SkillExtractor:
    return SkillExtractor(get_settings().skills_path)
