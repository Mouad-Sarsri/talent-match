"""Enrichit data/skills.json avec les outils logiciels d'O*NET (tous secteurs).

Usage :
    python scripts/build_skills_from_onet.py --software software_skills.csv \
        [--existing data/skills.json] [--out data/skills.json] [--min-occupations 3]

Principe : les entrées existantes sont conservées telles quelles (elles gagnent en cas de
doublon). On ajoute les outils O*NET qui apparaissent dans au moins N métiers (ou marqués
Hot Technology / In Demand), après élimination des libellés génériques ("Web browser
software") et trop longs. La catégorie vient du groupe de métiers (SOC) dominant.
Les compétences transversales (O*NET « skills ») sont ajoutées par une liste restreinte
avec alias français (SOFT_SKILLS) : leurs noms bruts (« Monitoring », « Science »)
produiraient trop de faux positifs dans un CV.
"""
import argparse
import collections
import csv
import json
import re
from pathlib import Path

SECTORS = {
    "11": "management", "13": "finance_gestion", "15": "informatique", "17": "ingenierie",
    "19": "sciences", "21": "social", "23": "juridique", "25": "education",
    "27": "communication_arts", "29": "sante", "31": "sante", "33": "securite",
    "35": "restauration", "37": "entretien", "39": "services_personne", "41": "vente",
    "43": "administratif", "45": "agriculture", "47": "construction", "49": "maintenance",
    "51": "production", "53": "transport",
}

VENDORS = ("Microsoft ", "Adobe ", "Autodesk ", "Oracle ", "Google ", "Atlassian ",
           "IBM ", "Amazon ", "Apple ", "The MathWorks ", "SAP ", "Salesforce ")
# mots trop courants pour servir d'alias une fois le fournisseur retiré
STOP_ALIASES = {"access", "word", "project", "office", "windows", "teams", "forms", "sheets",
                "docs", "drive", "maps", "translate", "search", "video", "music", "chat",
                "calendar", "mail", "home", "one", "live", "cloud", "platform", "analytics",
                "systems", "services", "express", "classroom", "sites", "photos", "keep"}

# présents dans presque tous les CV (liens de profil, visioconférence) : aucune valeur de tri
NOISY = {"facebook", "youtube", "linkedin", "twitter", "instagram", "zoom", "skype", "google meet",
         "social media sites", "internet explorer", "microsoft internet explorer", "google drive"}

# mots courants (français ou anglais) : le nom seul déclencherait de faux positifs
# (« tableau de bord », « blink »...). On garde l'outil sous un alias explicite (EXTRA).
AMBIGUOUS = {"tableau", "blink", "eko", "loom", "slack", "delphi technology", "squeegee",
             "groupme", "jamboard", "screencastify", "dropbox", "evernote"}

# Ajouts et corrections manuels, appliqués en dernier (nom -> catégorie, alias)
EXTRA = {
    "Tableau Software": ("informatique", ["tableau software", "tableau desktop", "tableau public"]),
    "SAP": ("outils_transversaux", ["sap erp", "sap s/4hana", "sap hana"]),
    "QuickBooks": ("finance_gestion", ["intuit quickbooks", "quickbooks online"]),
    "Sage": ("finance_gestion", ["sage 50", "sage 100", "sage compta"]),
    "Power BI": ("data_ml", ["powerbi", "microsoft power bi"]),
}

# Compétences transversales : nom canonique -> alias (FR + EN). Liste volontairement courte.
SOFT_SKILLS = {
    "Négociation": ["negotiation", "négociation commerciale"],
    "Gestion du temps": ["time management", "gestion des priorités"],
    "Esprit critique": ["critical thinking", "pensée critique"],
    "Écoute active": ["active listening"],
    "Résolution de problèmes": ["problem solving", "complex problem solving", "résolution de problème"],
    "Prise de décision": ["decision making", "judgment and decision making"],
    "Coordination": ["coordination d'équipe", "team coordination"],
    "Gestion d'équipe": ["management d'équipe", "team management", "encadrement d'équipe"],
    "Gestion budgétaire": ["gestion de budget", "budget management", "gestion financière"],
    "Orientation client": ["service client", "customer service", "relation client"],
    "Persuasion": ["persuasion", "argumentation commerciale"],
    "Formation et pédagogie": ["instructing", "pédagogie", "animation de formation"],
    "Contrôle qualité": ["quality control", "qualité", "contrôle de la qualité"],
    "Analyse des opérations": ["operations analysis", "analyse opérationnelle"],
    "Dépannage": ["troubleshooting", "diagnostic de pannes", "maintenance corrective"],
}


def clean_candidate(name: str) -> bool:
    if name.lower() in NOISY or name.lower() in AMBIGUOUS or len(name) < 3:  # « R », « C » : trop ambigus hors référentiel de base
        return False
    if len(name) > 40 or len(name.split()) > 4:
        return False
    if name.lower().endswith((" software", " tools", " systems", " applications")):
        return False  # libellé générique de catégorie, pas un outil nommé
    return bool(re.search(r"[A-Za-z]", name))


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--software", required=True)
    ap.add_argument("--existing", default="data/skills.json")
    ap.add_argument("--out", default="data/skills.json")
    ap.add_argument("--min-occupations", type=int, default=5)
    a = ap.parse_args()

    existing = json.loads(Path(a.existing).read_text(encoding="utf-8"))
    taken = {}
    for n, info in existing.items():
        for k in {n.lower(), *(x.lower() for x in info.get("aliases", []))}:
            taken[k] = n

    occ, sector, flags = collections.defaultdict(set), collections.defaultdict(collections.Counter), {}
    with open(a.software, encoding="utf-8", newline="") as f:
        for row in csv.DictReader(f):
            ex = row["Workplace Example"].strip()
            occ[ex].add(row["O*NET-SOC Code"])
            sector[ex][SECTORS.get(row["O*NET-SOC Code"][:2], "autre")] += 1
            if row["Hot Technology"] == "Y" or row["In Demand"] == "Y":
                flags[ex] = True

    result = dict(existing)
    added = 0
    for ex in sorted(occ, key=lambda e: -len(occ[e])):
        if not clean_candidate(ex):
            continue
        if len(occ[ex]) < a.min_occupations and not (flags.get(ex) and len(occ[ex]) >= 2):
            continue
        if ex.lower() in taken:
            continue
        # « Structured query language SQL » : la fin est déjà une compétence connue -> alias
        last = ex.split()[-1].lower()
        if last in taken and len(ex.split()) > 1:
            target = taken[last]
            result[target].setdefault("aliases", []).append(ex.lower())
            taken[ex.lower()] = target
            continue
        aliases = []
        for v in VENDORS:
            if ex.startswith(v):
                short = ex[len(v):].strip()
                if len(short) >= 4 and short.lower() not in STOP_ALIASES and short.lower() not in taken:
                    aliases.append(short.lower())
        # un outil présent dans de nombreux secteurs est transversal (Excel, Outlook...)
        cat = "outils_transversaux" if len(sector[ex]) >= 8 else sector[ex].most_common(1)[0][0]
        result[ex] = {"category": cat, "aliases": aliases}
        for k in {ex.lower(), *aliases}:
            taken[k] = ex
        added += 1

    for name, (cat, aliases) in EXTRA.items():
        if name in result:
            continue
        clean = [x for x in aliases if x.lower() not in taken]
        result[name] = {"category": cat, "aliases": clean}
        for k in {name.lower(), *(x.lower() for x in clean)}:
            taken[k] = name

    for name, aliases in SOFT_SKILLS.items():
        if name.lower() in taken:
            continue
        clean = [x for x in aliases if x.lower() not in taken]
        result[name] = {"category": "competence_transversale", "aliases": clean}
        for k in {name.lower(), *(x.lower() for x in clean)}:
            taken[k] = name

    Path(a.out).write_text(json.dumps(result, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(existing)} entrées existantes, {added} outils O*NET + compétences transversales ajoutés "
          f"-> {len(result)} au total ({a.out})")


if __name__ == "__main__":
    main()
