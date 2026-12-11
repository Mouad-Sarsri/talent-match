#!/usr/bin/env python3
"""Évaluation du score TalentMatch (section 4.7).

Entrées (dossier courant) :
  cvs/*.pdf|docx|txt      les CV du corpus
  offres.csv              id;titre;description;competences_obligatoires;competences_souhaitees;annees_min
  annotations.csv         offre;cv;note   (note humaine 0..3, nom du fichier CV avec extension)
Prérequis : pile Docker lancée (service d'analyse sur http://localhost:8000), pip install requests numpy matplotlib
Sorties : resultats.csv, resultats.md, figure-4-16.png, details-par-offre.csv
Lancement : python evaluer.py [--ml http://localhost:8000]
Les listes de compétences sont séparées par des virgules dans offres.csv.
"""
import argparse, csv, json, math, pathlib, sys

VARIANTES = {
    "Sémantique seule": (1.0, 0.0, 0.0),
    "Compétences seules": (0.0, 1.0, 0.0),
    "Expérience seule": (0.0, 0.0, 1.0),
    "Combinaison complète (0,6 / 0,3 / 0,1)": (0.6, 0.3, 0.1),
}
SEUIL_PERTINENT = 2   # une note >= 2 compte comme « adapté » pour la précision@k
K = 3


# ---------------------------------------------------------------- calcul des scores
def score_variante(sem, comp, exp, poids):
    """Même règle que le service : une composante absente (None) est retirée, les poids sont redistribués.
    Si la variante ne dispose d'aucune composante, le score est 0."""
    parts = [(v, w) for v, w in zip((sem, comp, exp), poids) if v is not None and w > 0]
    total = sum(w for _, w in parts)
    return 0.0 if total == 0 else 100.0 * sum(v * w for v, w in parts) / total


# ---------------------------------------------------------------- métriques
def _rangs(valeurs):
    """Rangs moyens (gère les ex æquo)."""
    ordre = sorted(range(len(valeurs)), key=lambda i: valeurs[i])
    rangs = [0.0] * len(valeurs)
    i = 0
    while i < len(ordre):
        j = i
        while j + 1 < len(ordre) and valeurs[ordre[j + 1]] == valeurs[ordre[i]]:
            j += 1
        for k in range(i, j + 1):
            rangs[ordre[k]] = (i + j) / 2 + 1
        i = j + 1
    return rangs


def spearman(x, y):
    rx, ry = _rangs(x), _rangs(y)
    mx, my = sum(rx) / len(rx), sum(ry) / len(ry)
    num = sum((a - mx) * (b - my) for a, b in zip(rx, ry))
    den = math.sqrt(sum((a - mx) ** 2 for a in rx) * sum((b - my) ** 2 for b in ry))
    return None if den == 0 else num / den   # indéfini si tous les scores ou toutes les notes sont égaux


def precision_at_k(scores, notes, k=K):
    top = sorted(range(len(scores)), key=lambda i: -scores[i])[:k]
    return sum(1 for i in top if notes[i] >= SEUIL_PERTINENT) / k


def ndcg_at_k(scores, notes, k=K):
    def dcg(ordre):
        return sum((2 ** notes[i] - 1) / math.log2(r + 2) for r, i in enumerate(ordre[:k]))
    ideal = dcg(sorted(range(len(notes)), key=lambda i: -notes[i]))
    if ideal == 0:
        return None
    return dcg(sorted(range(len(scores)), key=lambda i: -scores[i])) / ideal


def moyenne(valeurs):
    v = [x for x in valeurs if x is not None]
    return sum(v) / len(v) if v else None


def evaluer(composantes, notes):
    """composantes[(offre, cv)] = (sem, comp, exp) ; notes[(offre, cv)] = 0..3.
    Retourne (résumé par variante, détail par offre)."""
    offres = sorted({o for o, _ in notes})
    resume, detail = {}, []
    for nom, poids in VARIANTES.items():
        sp, pk, nd = [], [], []
        for o in offres:
            cvs = sorted(c for (oo, c) in notes if oo == o and (oo, c) in composantes)
            if len(cvs) < K:
                continue
            sc = [score_variante(*composantes[(o, c)], poids) for c in cvs]
            nt = [notes[(o, c)] for c in cvs]
            s, p, n = spearman(sc, nt), precision_at_k(sc, nt), ndcg_at_k(sc, nt)
            sp.append(s); pk.append(p); nd.append(n)
            detail.append((nom, o, len(cvs), s, p, n))
        resume[nom] = (moyenne(sp), moyenne(pk), moyenne(nd), len([x for x in pk if x is not None]))
    return resume, detail


# ---------------------------------------------------------------- appels au service d'analyse
def texte_offre(titre, description, obligatoires, souhaitees):
    """Même texte que le backend : titre, description, puis compétences (obligatoires d'abord)."""
    t = titre.strip() + ". " + description.strip()
    comp = list(obligatoires) + list(souhaitees)
    if comp:
        t += "\nCompétences : " + ", ".join(comp)
    return t[:8000]


def calculer_composantes(ml, dossier):
    import requests
    cache = pathlib.Path("cache-ml.json")
    c = json.loads(cache.read_text()) if cache.exists() else {"cv": {}, "offres": {}}
    # 1) CV
    for f in sorted((dossier / "cvs").iterdir()):
        if f.suffix.lower() in (".pdf", ".docx", ".txt") and f.name not in c["cv"]:
            with open(f, "rb") as fh:
                r = requests.post(f"{ml}/ml/parse-cv", files={"file": (f.name, fh)}, timeout=120)
            r.raise_for_status()
            j = r.json()
            c["cv"][f.name] = {"emb": j["embedding"], "skills": [s["name"] for s in j["skills"]],
                               "years": j["years_experience"], "warnings": j.get("warnings", [])}
            print("CV analysé :", f.name, "-", len(j["skills"]), "compétences,", j["years_experience"], "ans")
    # 2) offres
    with open(dossier / "offres.csv", newline="", encoding="utf-8-sig") as fh:
        offres = list(csv.DictReader(fh, delimiter=";"))
    for o in offres:
        if o["id"] in c["offres"]:
            continue
        ob = [s.strip() for s in o["competences_obligatoires"].split(",") if s.strip()]
        so = [s.strip() for s in o["competences_souhaitees"].split(",") if s.strip()]
        r = requests.post(f"{ml}/ml/embed", json={"text": texte_offre(o["titre"], o["description"], ob, so)}, timeout=60)
        r.raise_for_status()
        c["offres"][o["id"]] = {"emb": r.json()["embedding"], "ob": ob, "so": so,
                                "years": float(o["annees_min"]) if o["annees_min"].strip() else None}
        print("Offre vectorisée :", o["id"])
    cache.write_text(json.dumps(c))
    # 3) scores
    comp = {}
    for oid, of in c["offres"].items():
        for nom, cv in c["cv"].items():
            r = requests.post(f"{ml}/ml/score", timeout=60, json={
                "offer": {"embedding": of["emb"], "required_skills": of["ob"], "nice_to_have_skills": of["so"],
                          "min_years_experience": of["years"]},
                "candidate": {"embedding": cv["emb"], "skills": cv["skills"], "years_experience": cv["years"]}})
            r.raise_for_status()
            j = r.json()
            comp[(oid, nom)] = (j["semantic"]["score"], j["skills"]["score"], j["experience"]["score"])
    return comp


def lire_notes(chemin):
    notes = {}
    with open(chemin, newline="", encoding="utf-8-sig") as fh:
        for l in csv.DictReader(fh, delimiter=";"):
            n = int(l["note"])
            if not 0 <= n <= 3:
                sys.exit(f"Note invalide (0 à 3 attendu) : {l}")
            notes[(l["offre"], l["cv"])] = n
    return notes


def ecrire(resume, detail, n_offres):
    f = lambda x: "n/d" if x is None else f"{x:.2f}"
    with open("resultats.csv", "w", newline="", encoding="utf-8") as fh:
        w = csv.writer(fh, delimiter=";")
        w.writerow(["variante", "spearman", "precision_at_3", "ndcg_at_3", "offres_evaluees"])
        for k, (s, p, n, m) in resume.items():
            w.writerow([k, f(s), f(p), f(n), m])
    with open("details-par-offre.csv", "w", newline="", encoding="utf-8") as fh:
        w = csv.writer(fh, delimiter=";")
        w.writerow(["variante", "offre", "nb_cv", "spearman", "precision_at_3", "ndcg_at_3"])
        for r in detail:
            w.writerow([r[0], r[1], r[2], f(r[3]), f(r[4]), f(r[5])])
    lignes = ["| Variante du score | Spearman | Précision@3 | NDCG@3 |", "|---|---|---|---|"]
    for k, (s, p, n, m) in resume.items():
        lignes.append(f"| {k} | {f(s)} | {f(p)} | {f(n)} |")
    open("resultats.md", "w", encoding="utf-8").write("\n".join(lignes) + f"\n\nMoyennes sur {n_offres} offres.\n")
    print("\n".join(lignes))
    try:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        noms = list(resume)
        mesures = [("Spearman", 0), ("Précision@3", 1), ("NDCG@3", 2)]
        fig, ax = plt.subplots(figsize=(9, 4.2))
        larg = 0.26
        for i, (lib, idx) in enumerate(mesures):
            vals = [(resume[n][idx] or 0) for n in noms]
            ax.bar([x + i * larg for x in range(len(noms))], vals, larg, label=lib)
        ax.set_xticks([x + larg for x in range(len(noms))])
        ax.set_xticklabels([n.replace(" (", "\n(") for n in noms], fontsize=8)
        ax.set_ylim(min(0, ax.get_ylim()[0]), 1.0)
        ax.axhline(0, color="#888", lw=0.8)
        ax.set_title(f"Résultats par variante du score (moyenne sur {n_offres} offres)")
        ax.legend()
        fig.tight_layout()
        fig.savefig("figure-4-16.png", dpi=200)
        print("Figure écrite : figure-4-16.png")
    except Exception as e:  # matplotlib absent : le tableau suffit
        print("Figure non générée :", e)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--ml", default="http://localhost:8000")
    a = ap.parse_args()
    notes = lire_notes("annotations.csv")
    composantes = calculer_composantes(a.ml, pathlib.Path("."))
    manquants = [k for k in notes if k not in composantes]
    if manquants:
        print("Attention : annotations sans CV ou offre correspondants :", manquants[:5], "...")
    resume, detail = evaluer(composantes, notes)
    ecrire(resume, detail, len({o for o, _ in notes}))
