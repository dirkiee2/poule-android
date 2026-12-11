#!/usr/bin/env python3
"""Zet vlak voor het bouwen van een release-APK de geheime gegevens klaar.

Leest uit omgevingsvariabelen (in GitHub: Settings -> Secrets and variables -> Actions):
  GOOGLE_SERVICES_JSON  volledige inhoud van google-services.json uit de Firebase-console
  POULE_SPELERS         namen van de deelnemers, gescheiden door komma's

Schrijft (beide staan in .gitignore en komen nooit in git):
  app/google-services.json
  app/src/main/assets/poule_instellingen.json   {"spelers": [...], "webadres": "https://<project>.web.app"}

Druk nooit de inhoud of namen af: deze repository is openbaar.
"""
import json
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app"
PAKKETNAAM = "nl.tweededivisiepoule.app"


def fout(tekst: str) -> None:
    print(f"::error::{tekst}")
    sys.exit(1)


def main() -> None:
    gs_tekst = os.environ.get("GOOGLE_SERVICES_JSON", "").strip()
    spelers_tekst = os.environ.get("POULE_SPELERS", "").strip()
    if not gs_tekst:
        fout("GitHub-geheim GOOGLE_SERVICES_JSON ontbreekt.")
    if not spelers_tekst:
        fout("GitHub-geheim POULE_SPELERS ontbreekt.")

    try:
        gs = json.loads(gs_tekst)
    except Exception:
        fout("GOOGLE_SERVICES_JSON is geen geldig JSON-bestand. Plak de hele inhoud van google-services.json.")

    project_id = (gs.get("project_info") or {}).get("project_id", "").strip()
    if not project_id:
        fout("GOOGLE_SERVICES_JSON mist project_info.project_id.")

    clients = gs.get("client") or []
    pakketten = [
        (c.get("client_info") or {}).get("android_client_info", {}).get("package_name", "")
        for c in clients
    ]
    if PAKKETNAAM not in pakketten:
        fout(f"GOOGLE_SERVICES_JSON bevat geen Android-app met pakketnaam {PAKKETNAAM}.")

    spelers = [s.strip() for s in spelers_tekst.split(",") if s.strip()]
    if not spelers:
        fout("POULE_SPELERS is leeg.")
    if len(spelers) != len(set(spelers)):
        fout("POULE_SPELERS bevat een naam twee keer.")

    (APP / "google-services.json").write_text(json.dumps(gs, indent=2) + "\n", encoding="utf-8")

    assets_dir = APP / "src" / "main" / "assets"
    assets_dir.mkdir(parents=True, exist_ok=True)
    instellingen = {
        "spelers": spelers,
        "webadres": f"https://{project_id}.web.app",
    }
    (assets_dir / "poule_instellingen.json").write_text(
        json.dumps(instellingen, ensure_ascii=False),
        encoding="utf-8",
    )

    print(f"Ingesteld: Firebase-project gevonden voor {PAKKETNAAM}, {len(spelers)} deelnemers.")


if __name__ == "__main__":
    main()
