#!/usr/bin/env python3
"""Material You-, taal- en privacycontrole voor poule-android.

Controleert alle Kotlin-, XML- en tekstbestanden op:
  1. Material You-hygiëne: geen harde kleuren (`Color(0x...)`, `Color.White`, `Color.Black`,
     `Color.Gray`) in UI-bestanden — gebruik altijd `MaterialTheme.colorScheme` of `LocalPouleKleuren`.
  2. Geen oude Material 2-componenten (`androidx.compose.material.Text/Surface/MaterialTheme/...`).
  3. Nederlands in de app: geen veelvoorkomende Engelse UI-woorden in zichtbare teksten.
  4. Privacy voor de openbare repository: geen geheimen, sleutels of e-mailadressen in de code.

Onderdruk een bewuste uitzondering op één regel met `check-material: ignore` of
`check-material: ignore=<regel>`, of voor een blok met `check-material: ignore-start=<regel>`
en `check-material: ignore-end`.
"""
from __future__ import annotations

import argparse
import re
import sys
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

SKIP_DIRS = {".git", ".gradle", "build", ".idea", "gradle"}
TEXT_SUFFIXES = {".kt", ".kts", ".xml", ".json", ".py", ".yml", ".yaml", ".mjs", ".md"}

HARDE_KLEUR_RE = re.compile(
    r"\bColor\s*\(\s*0x[0-9A-Fa-f]{6,8}[Ll]?\s*\)"
    r"|\bColor\.(White|Black|Gray|DarkGray|LightGray|Red|Green|Blue|Yellow|Cyan|Magenta)\b"
    r"|\bandroid\.graphics\.Color\.(WHITE|BLACK|RED|GREEN|BLUE|GRAY|TRANSPARENT)\b"
)
M2_IMPORT_RE = re.compile(r"^\s*import\s+androidx\.compose\.material\.(?!icons\.)")
GEHEIM_RE = re.compile(
    r"AIza[0-9A-Za-z_-]{35}"
    r"|-----BEGIN\s+[A-Z ]*PRIVATE KEY-----"
    r"|sk-ant-[A-Za-z0-9_-]{10,}"
    r"|\b\"type\"\s*:\s*\"service_account\""
)
EMAIL_RE = re.compile(r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b")
ENGELS_UI_RE = re.compile(
    r'"[^"]*\b(Loading|Submit|Cancel|Settings|Standings|Matches|Predictions|Scorer|Sign in|Log out)\b[^"]*"'
)


@dataclass
class Bevinding:
    pad: str
    regel: int
    ernst: str
    code: str
    bericht: str


def is_genegeerd(regel: str, actief_blok: set[str], code: str) -> bool:
    if "all" in actief_blok or code in actief_blok:
        return True
    m = re.search(r"check-material:\s*ignore(?:=([a-z0-9,-]+))?", regel)
    if not m:
        return False
    if not m.group(1):
        return True
    return code in {x.strip() for x in m.group(1).split(",")}


def controleer_bestand(pad: Path, rel: str) -> list[Bevinding]:
    bevindingen: list[Bevinding] = []
    try:
        regels = pad.read_text(encoding="utf-8").splitlines()
    except UnicodeDecodeError:
        return bevindingen

    is_ui_kt = rel.startswith("app/src/main/java/") and rel.endswith(".kt")
    is_check_script = rel == "tools/check_material.py"
    actief_blok: set[str] = set()

    for idx, regel in enumerate(regels, start=1):
        start_m = re.search(r"check-material:\s*ignore-start(?:=([a-z0-9,-]+))?", regel)
        if start_m:
            if not start_m.group(1):
                actief_blok.add("all")
            else:
                actief_blok.update(x.strip() for x in start_m.group(1).split(","))
        if "check-material: ignore-end" in regel:
            actief_blok.clear()

        if not is_check_script and GEHEIM_RE.search(regel) and not is_genegeerd(regel, actief_blok, "secret"):
            bevindingen.append(Bevinding(rel, idx, "error", "secret", "Mogelijke geheime sleutel gevonden in openbare repository."))

        if (
            not is_check_script
            and rel != "README.md"
            and rel != "CLAUDE.md"
            and EMAIL_RE.search(regel)
            and not is_genegeerd(regel, actief_blok, "email")
        ):
            bevindingen.append(Bevinding(rel, idx, "error", "email", "E-mailadres gevonden in openbare repository."))

        if is_ui_kt:
            if M2_IMPORT_RE.search(regel) and not is_genegeerd(regel, actief_blok, "material2-import"):
                bevindingen.append(Bevinding(rel, idx, "error", "material2-import", "Material 2-import gebruikt; gebruik androidx.compose.material3.*."))

            if HARDE_KLEUR_RE.search(regel) and not is_genegeerd(regel, actief_blok, "hardcoded-color"):
                bevindingen.append(
                    Bevinding(
                        rel,
                        idx,
                        "warn",
                        "hardcoded-color",
                        "Harde kleur in UI-code; gebruik MaterialTheme.colorScheme of LocalPouleKleuren.",
                    )
                )

            if ENGELS_UI_RE.search(regel) and not is_genegeerd(regel, actief_blok, "dutch-ui"):
                bevindingen.append(
                    Bevinding(
                        rel,
                        idx,
                        "warn",
                        "dutch-ui",
                        "Mogelijk Engels UI-woord gevonden; alle teksten in de app moeten gewoon Nederlands zijn.",
                    )
                )

    return bevindingen


def controleer_verboden_bestanden(doel: Path) -> list[Bevinding]:
    bevindingen: list[Bevinding] = []
    for verboden in ("app/google-services.json", "app/src/main/assets/poule_instellingen.json"):
        p = doel / verboden
        if p.exists():
            bevindingen.append(
                Bevinding(
                    verboden,
                    1,
                    "warn",
                    "secret-file",
                    "Geheim configuratiebestand aanwezig op schijf (zorg dat het niet in git komt).",
                )
            )
    return bevindingen


def main() -> int:
    parser = argparse.ArgumentParser(description="Material You- en privacycontrole voor poule-android.")
    parser.add_argument("pad", nargs="?", default=".", help="Map om te controleren")
    parser.add_argument("--strict", action="store_true", help="Behandel waarschuwingen ook als fout")
    parser.add_argument("--allow-secret-files", action="store_true", help="Sta google-services.json op schijf toe (tijdens release-bouw)")
    args = parser.parse_args()

    doel = (ROOT / args.pad).resolve() if not Path(args.pad).is_absolute() else Path(args.pad)
    bevindingen: list[Bevinding] = []

    if not args.allow_secret_files:
        bevindingen.extend(controleer_verboden_bestanden(doel))

    for p in sorted(doel.rglob("*")):
        if not p.is_file():
            continue
        rel_parts = p.relative_to(doel).parts
        if any(part in SKIP_DIRS for part in rel_parts):
            continue
        if p.suffix.lower() not in TEXT_SUFFIXES:
            continue
        rel = p.relative_to(doel).as_posix()
        bevindingen.extend(controleer_bestand(p, rel))

    fouten = [b for b in bevindingen if b.ernst == "error"]
    waarschuwingen = [b for b in bevindingen if b.ernst == "warn"]

    for b in bevindingen:
        print(f"{b.pad}:{b.regel}: {b.ernst} [{b.code}] {b.bericht}")

    if not bevindingen:
        print("check_material: alles schoon (Material You, Nederlands, privacy).")
        return 0

    if fouten or (args.strict and waarschuwingen):
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
