"""Extraction des expériences professionnelles et des formations (listes structurées).

Approche heuristique, sans référentiel : on repère dans chaque section les lignes qui
portent une période (« 2021 – 2023 », « mars 2020 – présent », « 03/2019 – 06/2021 »),
on en fait un point d'ancrage par entrée, puis on déduit intitulé / organisation à partir
des lignes voisines. Deux mises en page courantes sont gérées :
  - « Développeur Java – Acme (2021 – 2023) »      : tout sur la ligne de la période ;
  - « Développeur Java » / « Acme » / « 2021 – 2023 » : période après les intitulés, ou
    « 2021 – 2023 » suivie des intitulés.
Limite assumée : une mise en page atypique donne des champs vides ou décalés. Comme pour
le reste de l'extraction, le candidat vérifie et corrige.
"""
import re
from dataclasses import dataclass, field

_MONTHS = {
    "janvier": 1, "janv": 1, "january": 1, "jan": 1,
    "février": 2, "fevrier": 2, "févr": 2, "fév": 2, "february": 2, "feb": 2,
    "mars": 3, "march": 3, "mar": 3,
    "avril": 4, "april": 4, "avr": 4, "apr": 4,
    "mai": 5, "may": 5,
    "juin": 6, "june": 6, "jun": 6,
    "juillet": 7, "july": 7, "juil": 7, "jul": 7,
    "août": 8, "aout": 8, "august": 8, "aug": 8,
    "septembre": 9, "september": 9, "sept": 9, "sep": 9,
    "octobre": 10, "october": 10, "oct": 10,
    "novembre": 11, "november": 11, "nov": 11,
    "décembre": 12, "decembre": 12, "december": 12, "déc": 12, "dec": 12,
}
_MONTH_RX = "|".join(sorted(map(re.escape, _MONTHS), key=len, reverse=True))
_PRESENT = r"présent|present|actuel|actuellement|aujourd'hui|aujourd’hui|ce jour|now|current|en cours|à date"

# un point de date : « 2021 », « 03/2021 », « mars 2021 »
_DATE = rf"(?:(?:\d{{1,2}}/|(?:{_MONTH_RX})\.?\s+))?(?:19|20)\d{{2}}"
_PERIOD = re.compile(
    rf"(?P<start>{_DATE})\s*(?:-|–|—|à|to|au|/)\s*(?P<end>{_DATE}|{_PRESENT})",
    re.IGNORECASE,
)
_SINGLE_YEAR = re.compile(r"(?<!\d)((?:19|20)\d{2})(?!\d)")

_BULLET = re.compile(r"^\s*[•\-–—*▪●◦·>]+\s*")
_SEPARATORS = re.compile(r"\s+[|–—\-@·•]\s+|\s*\|\s*|\s+(?:chez|at|@)\s+", re.IGNORECASE)

# en formation, la virgule sépare aussi diplôme et établissement (« Licence, Université X »)
_EDU_SEPARATORS = re.compile(_SEPARATORS.pattern + r"|,\s+", re.IGNORECASE)

_DEGREE_WORDS = re.compile(
    r"licence|master|mast[èe]re|ing[ée]nieur|cycle|dipl[oô]me|bachelor|doctorat|ph\.?d|"
    r"\bbac\b|baccalaur[ée]at|\bdut\b|\bbts\b|\bdeug\b|\bmba\b|certificat|formation|"
    r"bac\s*\+\s*\d|degree",
    re.IGNORECASE,
)
_INSTITUTION_WORDS = re.compile(
    r"universit|[ée]cole|ecole|facult[ée]|institut|lyc[ée]e|college|collège|school|"
    r"academy|acad[ée]mie|\bens[a-z]{1,4}\b|\bencg\b|\best\b|\bfst\b|\bfsr\b|\binpt\b|\bemsi\b|"
    r"\bum6p\b|polytechnique|centrale|supinfo|\bofppt\b",
    re.IGNORECASE,
)


@dataclass
class ExperienceEntry:
    job_title: str | None = None
    company_name: str | None = None
    start_date: str | None = None  # "YYYY" ou "YYYY-MM"
    end_date: str | None = None
    current: bool = False
    description: str | None = None


@dataclass
class EducationEntry:
    degree: str | None = None
    institution: str | None = None
    start_year: int | None = None
    end_year: int | None = None


@dataclass
class _Anchor:
    line: int
    period: tuple[str, str] | None  # (début, fin) texte brut
    header_text: str  # texte de la ligne de période sans la période
    header_lines: list[int] = field(default_factory=list)
    body_start: int = 0
    entry_start: int = 0


def parse_date(token: str | None) -> str | None:
    """« mars 2021 » -> '2021-03' ; '03/2021' -> '2021-03' ; '2021' -> '2021'."""
    if not token:
        return None
    year = re.search(r"(?:19|20)\d{2}", token)
    if not year:
        return None
    rest = token[: year.start()].strip().rstrip(".").lower()
    month = None
    if rest.endswith("/") and rest[:-1].isdigit():
        month = int(rest[:-1])
    elif rest in _MONTHS:
        month = _MONTHS[rest]
    if month and 1 <= month <= 12:
        return f"{year.group(0)}-{month:02d}"
    return year.group(0)


def _clean(line: str) -> str:
    return _BULLET.sub("", line).strip(" \t,;:()[]|–—-")


def _is_bullet(line: str) -> bool:
    return bool(_BULLET.match(line)) and len(_BULLET.sub("", line).strip()) > 0


def _anchors(lines: list[str], use_periods_only: bool) -> list[_Anchor]:
    found: list[_Anchor] = []
    for i, line in enumerate(lines):
        m = _PERIOD.search(line)
        if m:
            header = (line[: m.start()] + " " + line[m.end():]).strip()
            found.append(_Anchor(i, (m.group("start"), m.group("end")), _clean(header)))
        elif not use_periods_only:
            years = _SINGLE_YEAR.findall(line)
            # une ligne qui contient une année isolée comme entrée de formation (« Master – 2021 »).
            # Une ligne à puce n'en est une que si elle nomme un diplôme ou un établissement :
            # « • Master Cybersécurité — Université X, 2019 » est une formation, pas une description.
            is_entry_bullet = _is_bullet(line) and bool(
                _DEGREE_WORDS.search(line) or _INSTITUTION_WORDS.search(line)
            )
            if len(years) == 1 and (not _is_bullet(line) or is_entry_bullet) and len(line) < 140:
                y = years[0]
                header = _SINGLE_YEAR.sub("", line).strip()
                found.append(_Anchor(i, (y, y), _clean(header)))
    return found


def _header_like(line: str) -> bool:
    """Un intitulé ou un nom d'organisation : court, sans puce, sans période, sans point final."""
    t = line.strip()
    return bool(t) and len(t) <= 90 and not _is_bullet(t) and not _PERIOD.search(t) and not t.endswith(".")


def _before(lines: list[str], idx: int, floor: int) -> list[int]:
    """Jusqu'à 2 lignes d'intitulé juste avant la période ; une seule si la plus proche
    contient déjà un séparateur (« Titre – Société »), pour ne pas prendre la fin de l'entrée
    précédente."""
    j = idx - 1
    while j >= floor and not lines[j].strip():
        j -= 1
    if j < floor or not _header_like(lines[j]):
        return []
    if _SEPARATORS.search(lines[j]) or j - 1 < floor or not _header_like(lines[j - 1]):
        return [j]
    return [j - 1, j]


def _after(lines: list[str], idx: int, ceiling: int) -> list[int]:
    out: list[int] = []
    j = idx + 1
    while j < ceiling and len(out) < 2:
        if not lines[j].strip():
            if out:
                break
            j += 1
            continue
        if not _header_like(lines[j]):
            break
        out.append(j)
        if _SEPARATORS.search(lines[j]):
            break
        j += 1
    return out


def _segment(text: str, periods_only: bool) -> tuple[list[str], list[_Anchor]]:
    lines = text.split("\n")
    anchors = _anchors(lines, periods_only)
    if not anchors:
        return lines, []
    ceilings = [anchors[k + 1].line if k + 1 < len(anchors) else len(lines) for k in range(len(anchors))]

    # 1re passe : où se trouvent les intitulés des lignes qui ne contiennent que la période ?
    floor = 0
    votes: list[str | None] = []
    for a, ceil in zip(anchors, ceilings):
        if a.header_text and len(a.header_text) >= 3:
            votes.append(None)
        else:
            b, af = _before(lines, a.line, floor), _after(lines, a.line, ceil)
            votes.append("B" if b and not af else "A" if af and not b else "AMB" if b and af else "NONE")
        floor = a.line + 1
    # mise en page majoritaire du CV pour les cas ambigus (les entrées d'un CV se ressemblent)
    layout = "B" if votes.count("B") > votes.count("A") else "A"

    floor = 0
    for a, ceil, vote in zip(anchors, ceilings, votes):
        if vote is None:
            a.header_lines, a.entry_start, a.body_start = [a.line], a.line, a.line + 1
        else:
            mode = layout if vote == "AMB" else vote
            if mode == "A":
                hl = _after(lines, a.line, ceil)
                a.header_lines, a.entry_start = hl, a.line
                a.body_start = (hl[-1] + 1) if hl else a.line + 1
            else:
                hl = _before(lines, a.line, floor)
                a.header_lines = hl
                a.entry_start = hl[0] if hl else a.line
                a.body_start = a.line + 1
        floor = a.body_start
    return lines, anchors


def _split_title_org(parts: list[str]) -> tuple[str | None, str | None]:
    parts = [p for p in (_clean(x) for x in parts) if p]
    if not parts:
        return None, None
    if len(parts) == 1:
        pieces = [p for p in _SEPARATORS.split(parts[0]) if p.strip()]
        if len(pieces) >= 2:
            return _clean(pieces[0]), _clean(pieces[1])
        return parts[0], None
    return parts[0], parts[1]


def extract_experiences(section_text: str | None) -> list[ExperienceEntry]:
    if not section_text:
        return []
    lines, anchors = _segment(section_text, periods_only=True)
    entries: list[ExperienceEntry] = []
    for k, a in enumerate(anchors):
        end_of_entry = anchors[k + 1].entry_start if k + 1 < len(anchors) else len(lines)
        header_src = [a.header_text] if a.header_lines == [a.line] else [lines[j] for j in a.header_lines]
        title, company = _split_title_org(header_src)
        body = [_clean(lines[j]) for j in range(a.body_start, end_of_entry) if lines[j].strip()]
        start_raw, end_raw = a.period or (None, None)
        current = bool(end_raw and re.fullmatch(_PRESENT, end_raw.strip(), re.IGNORECASE))
        if not (title or company):
            continue
        entries.append(
            ExperienceEntry(
                job_title=title,
                company_name=company,
                start_date=parse_date(start_raw),
                end_date=None if current else parse_date(end_raw),
                current=current,
                description="\n".join(b for b in body if b) or None,
            )
        )
    return entries


def extract_educations(section_text: str | None) -> list[EducationEntry]:
    if not section_text:
        return []
    lines, anchors = _segment(section_text, periods_only=False)
    entries: list[EducationEntry] = []
    for k, a in enumerate(anchors):
        end_of_entry = anchors[k + 1].entry_start if k + 1 < len(anchors) else len(lines)
        if a.header_lines == [a.line]:
            candidates = [a.header_text]
        else:
            candidates = [lines[j] for j in a.header_lines]
        candidates += [lines[j] for j in range(a.body_start, end_of_entry) if lines[j].strip()]
        candidates = [c for c in (_clean(x) for x in candidates) if c]
        pieces = [p for c in candidates for p in _EDU_SEPARATORS.split(c) if p and p.strip()]
        pieces = [_clean(p) for p in pieces if _clean(p)]
        degree = next((p for p in pieces if _DEGREE_WORDS.search(p)), None)
        institution = next((p for p in pieces if _INSTITUTION_WORDS.search(p) and p != degree), None)
        if degree is None and pieces:
            degree = next((p for p in pieces if p != institution), None)
        if institution is None:
            institution = next((p for p in pieces if p != degree), None)
        if not (degree or institution):
            continue
        s, e = a.period or (None, None)
        sy = parse_date(s)
        ey = parse_date(e)
        entries.append(
            EducationEntry(
                degree=degree,
                institution=institution,
                start_year=int(sy[:4]) if sy and sy != ey else None,
                end_year=int(ey[:4]) if ey else (int(sy[:4]) if sy else None),
            )
        )
    return entries


# ------------------------------------------------------------------ repli sans titre de section
# Mots qui désignent un diplôme à eux seuls. « ingénieur » et « formation » en sont exclus : ils
# décrivent aussi un poste (« Ingénieur logiciel ») ou une activité (« Formation des juniors »).
_STRONG_DEGREE = re.compile(
    r"licence|master|mast[èe]re|bachelor|doctorat|ph\.?d|\bbac\b|baccalaur[ée]at|\bdut\b|\bbts\b|"
    r"\bdeug\b|\bmba\b|dipl[oô]me|cycle\s+ing[ée]nieur|bac\s*\+\s*\d|degree",
    re.IGNORECASE,
)
_HAS_YEAR = re.compile(r"(?<!\d)(?:19|20)\d{2}(?!\d)")


def extract_educations_by_content(
    text: str, job_sections: list[str | None] | None = None
) -> list[EducationEntry]:
    """Repli quand aucun titre de formation n'est reconnu : repère les lignes qui ressemblent à une
    formation (diplôme + année, ou établissement) et les passe à l'extracteur habituel.

    ``job_sections`` : textes des sections reconnues comme expérience/projets. Leurs lignes ne sont
    retenues que si elles nomment un établissement, pour ne pas prendre « Ingénieur chez X, 2021-2023 »
    pour un diplôme.
    """
    lines = [ln.rstrip() for ln in text.split("\n")]
    job_lines = {
        ln.strip() for section in (job_sections or []) if section for ln in section.split("\n") if ln.strip()
    }

    def has_context(ln: str) -> bool:
        return bool(_HAS_YEAR.search(ln) or _INSTITUTION_WORDS.search(ln) or _DEGREE_WORDS.search(ln))

    selected: set[int] = set()
    for i, line in enumerate(lines):
        if not line.strip():
            continue
        window = " ".join(lines[max(0, i - 1): i + 2])
        has_institution = bool(_INSTITUTION_WORDS.search(line))
        strong_degree = bool(_STRONG_DEGREE.search(line))
        in_job_section = line.strip() in job_lines
        if in_job_section:
            ok = has_institution and bool(_STRONG_DEGREE.search(window) or _HAS_YEAR.search(window))
        else:
            ok = (strong_degree and bool(_HAS_YEAR.search(window) or _INSTITUTION_WORDS.search(window))) or (
                has_institution and bool(_DEGREE_WORDS.search(window) or _HAS_YEAR.search(window))
            )
        if ok:
            selected.add(i)
    if not selected:
        return []

    # on garde aussi les lignes voisines utiles (la date ou l'établissement sur la ligne d'à côté)
    for i in list(selected):
        for j in (i - 1, i + 1):
            if 0 <= j < len(lines) and lines[j].strip() and j not in selected and has_context(lines[j]) \
                    and lines[j].strip() not in job_lines:
                selected.add(j)

    blocks: list[list[str]] = []
    previous = -2
    for i in sorted(selected):
        if i != previous + 1:
            blocks.append([])
        blocks[-1].append(lines[i])
        previous = i
    synthetic = "\n\n".join("\n".join(b) for b in blocks)
    return extract_educations(synthetic)
