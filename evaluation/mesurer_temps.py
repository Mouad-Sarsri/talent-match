#!/usr/bin/env python3
"""Mesure des temps de réponse (tableau 4.7). Prérequis : pile Docker lancée, jeu de démonstration chargé,
pip install requests. Lancement :
  python mesurer_temps.py --mdp VOTRE_DEMO_PASSWORD [--n 30]
Mesure : liste des offres (public), candidatures d'une offre triées par score (recruteur),
dépôt + analyse d'un CV (candidat), et analyse directe par le service d'analyse."""
import argparse, statistics, time, requests, pathlib

def stats(nom, v):
    v = sorted(v)
    p95 = v[min(len(v) - 1, int(round(0.95 * (len(v) - 1))))]
    print(f"{nom:55s} n={len(v):3d}  médiane={statistics.median(v)*1000:8.0f} ms  p95={p95*1000:8.0f} ms  max={v[-1]*1000:8.0f} ms")

def token(kc, user, mdp):
    r = requests.post(f"{kc}/realms/talent-match/protocol/openid-connect/token",
                      data={"grant_type": "password", "client_id": "talent-match-frontend", "username": user, "password": mdp}, timeout=30)
    r.raise_for_status()
    return {"Authorization": "Bearer " + r.json()["access_token"]}

def chrono(f, n):
    out = []
    for _ in range(n):
        t = time.perf_counter(); f(); out.append(time.perf_counter() - t)
    return out

ap = argparse.ArgumentParser()
ap.add_argument("--api", default="http://localhost:8080"); ap.add_argument("--kc", default="http://localhost:8081")
ap.add_argument("--ml", default="http://localhost:8000"); ap.add_argument("--mdp", required=True)
ap.add_argument("--cv", default="../docs/demo/cv/CV_Karim_Alaoui.pdf"); ap.add_argument("--n", type=int, default=30)
a = ap.parse_args()

requests.get(a.api + "/api/offers", timeout=30)  # échauffement
stats("GET /api/offers (public)", chrono(lambda: requests.get(a.api + "/api/offers", timeout=30).raise_for_status(), a.n))

rec = token(a.kc, "recruteur@demo.ma", a.mdp)
offres = requests.get(a.api + "/api/offers", timeout=30).json()["items"]
# on prend l'offre la plus chargée en candidatures si possible : à défaut, la première
oid = offres[0]["id"]
stats("GET /api/offers/{id}/applications (recruteur)", chrono(lambda: requests.get(f"{a.api}/api/offers/{oid}/applications", headers=rec, timeout=30).raise_for_status(), a.n))

cand = token(a.kc, "candidat1@demo.ma", a.mdp)
cv = pathlib.Path(a.cv)
def depot():
    with open(cv, "rb") as fh:
        r = requests.post(a.api + "/api/cv", headers=cand, files={"file": (cv.name, fh)}, timeout=120)
    assert r.status_code in (201, 202), r.text
stats("POST /api/cv (dépôt + analyse, bout en bout)", chrono(depot, min(a.n, 10)))

def analyse():
    with open(cv, "rb") as fh:
        requests.post(a.ml + "/ml/parse-cv", files={"file": (cv.name, fh)}, timeout=120).raise_for_status()
stats("POST /ml/parse-cv (service d'analyse seul)", chrono(analyse, min(a.n, 10)))
print("\nNote : le premier appel après démarrage charge le modèle (plus lent) ; il est exclu en lançant le script deux fois.")
