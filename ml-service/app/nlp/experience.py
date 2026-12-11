"""Estimation des années d'expérience professionnelle.

Deux signaux combinés (on retient le plus grand) :
  1. une déclaration explicite : « 5 ans d'expérience », « 3+ years of experience » ;
  2. la somme des périodes datées de la section « Expérience » (fusion des
     chevauchements pour ne pas compter deux fois deux postes simultanés).

Limite connue : granularité à l'année (les mois ne sont pas exploités) ; une période
« 2022 – 2022 » compte 0. Estimation volontairement prudente.
"""
import re
from datetime import date

_PRESENT = r"présent|present|actuel|aujourd'hui|aujourd’hui|ce jour|now|current|en cours"

_STATED = re.compile(
    r"(\d{1,2})\s*\+?\s*(?:ans?|years?|yrs?)\s+(?:d['’]\s*)?"
    r"(?:expérience|experience|of experience|d'exp)",
    re.IGNORECASE,
)

_RANGE = re.compile(
    rf"(?:\d{{1,2}}/)?((?:19|20)\d{{2}})\s*(?:-|–|—|à|to|au)\s*"
    rf"(?:(?:[A-Za-zéûàù]+\.?\s+|\d{{1,2}}/)?((?:19|20)\d{{2}})|({_PRESENT}))",
    re.IGNORECASE,
)


def estimate_years(full_text: str, sections: dict[str, str], today: date | None = None) -> float:
    current_year = (today or date.today()).year

    stated = [int(m.group(1)) for m in _STATED.finditer(full_text)]
    stated_years = float(max(stated)) if stated else 0.0

    scope = sections.get("experience")
    if not scope:
        # Pas de section « expérience » identifiée : tout le texte sauf formation/loisirs
        scope = "\n".join(
            t for name, t in sections.items() if name not in {"education", "interests"}
        ) or full_text

    intervals = []
    for m in _RANGE.finditer(scope):
        start = int(m.group(1))
        end = current_year if m.group(3) else int(m.group(2))
        if start <= end <= current_year and end - start <= 50:
            intervals.append((start, end))

    return round(max(stated_years, _merged_length(intervals)), 1)


def _merged_length(intervals: list[tuple[int, int]]) -> float:
    if not intervals:
        return 0.0
    intervals.sort()
    total = 0
    cur_start, cur_end = intervals[0]
    for start, end in intervals[1:]:
        if start <= cur_end:
            cur_end = max(cur_end, end)
        else:
            total += cur_end - cur_start
            cur_start, cur_end = start, end
    total += cur_end - cur_start
    return float(total)
