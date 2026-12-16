#!/usr/bin/env python3
"""Genereert het Android adaptive app-icoon en meldingsicoon in dezelfde stijl als het iOS 27-icoon.

Vormgeving (1-op-1 gelijk aan het iOS 27-icoon uit poule-ios):
  - Diep donkerblauwe achtergrond met subtiel licht-van-boven verloop en zachte blauwe gloed
  - Donkere bolschijf achter de voetbal
  - Krachtige glanzende blauwe ring met gekleurde gloed en lichte glansrand bovenop
  - Donkere saffierblauwe middenvijfhoek met subtiele glansrand
  - 5 scherpe witte voetbalvlakken met gelijke naden rondom
  - Monochrome versie (Material You thema-icoon) en 24dp statusbalk-icoon (ic_melding)

Alle maten passen ruim binnen de veilige 66dp-cirkel van het 108dp Android adaptive-icon-doek.

Gebruik: python3 scripts/maak_icoon.py
"""

from __future__ import annotations

import math
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DRAWABLE = ROOT / "app" / "src" / "main" / "res" / "drawable"

# Schaling van het 1024x1024 iOS-doek (R_RING_UIT=387) naar het 108x108 Android-doek (R_RING_UIT=29.0).
# 29.0 dp straal = 58 dp doorsnede binnen het 72 dp zichtbare masker (80,5%) en ruim binnen de 66 dp veilige zone.
CX, CY = 54.0, 54.0
SCALE = 29.0 / 387.0

R_BAL = 316.0 * SCALE          # ~23.68
R_PENT = 108.0 * SCALE         # ~8.09
R_NAAD_EIND = 228.0 * SCALE    # ~17.09
NAAD_HALF = 11.5 * SCALE       # ~0.86 (totale naad 1.72 dp)
R_RING_IN = 339.0 * SCALE      # ~25.40
R_RING_UIT = 387.0 * SCALE     # 29.00
R_SCHIJF = 347.0 * SCALE       # ~26.00


def lijn_snijpunt(p1, d1, p2, d2):
    det = d1[0] * d2[1] - d1[1] * d2[0]
    dx = p2[0] - p1[0]
    dy = p2[1] - p1[1]
    t = (dx * d2[1] - dy * d2[0]) / det
    return (p1[0] + t * d1[0], p1[1] + t * d1[1])


def cirkel_snijpunt(p, d, cx, cy, r):
    ox, oy = p[0] - cx, p[1] - cy
    a = d[0] * d[0] + d[1] * d[1]
    b = 2 * (ox * d[0] + oy * d[1])
    c = ox * ox + oy * oy - r * r
    disc = math.sqrt(max(0.0, b * b - 4 * a * c))
    t = (-b + disc) / (2 * a)
    return (p[0] + t * d[0], p[1] + t * d[1])


def krimp(a, b, r):
    dx, dy = b[0] - a[0], b[1] - a[1]
    d = math.hypot(dx, dy)
    s = min(r, d * 0.35) / d
    return (a[0] + dx * s, a[1] + dy * s)


def cirkel_pad(cx: float, cy: float, r: float, sweep: int = 0) -> str:
    return (
        f"M {cx + r:.3f},{cy:.3f} "
        f"A {r:.3f},{r:.3f} 0 1,{sweep} {cx - r:.3f},{cy:.3f} "
        f"A {r:.3f},{r:.3f} 0 1,{sweep} {cx + r:.3f},{cy:.3f} Z"
    )


def ring_pad(cx: float, cy: float, r_uit: float, r_in: float) -> str:
    return f"{cirkel_pad(cx, cy, r_uit, sweep=0)} {cirkel_pad(cx, cy, r_in, sweep=1)}"


def afgerond_paneel_pad(punten, cx, cy, boog_r, afronding, boog_afronding) -> str:
    def schuif_langs_boog(p, delta_hoek):
        a = math.atan2(p[1] - cy, p[0] - cx) + delta_hoek
        return (cx + boog_r * math.cos(a), cy + boog_r * math.sin(a))

    p0, p1, p2, p3, p4, p5 = punten
    c0_in, c0_out = krimp(p0, p5, afronding), krimp(p0, p1, afronding)
    c1_in, c1_out = krimp(p1, p0, afronding), krimp(p1, p2, afronding)
    c2_in, c2_out = krimp(p2, p1, afronding), krimp(p2, p3, afronding)
    c5_in, c5_out = krimp(p5, p4, afronding), krimp(p5, p0, afronding)

    d_boog = boog_afronding / boog_r
    c3_in = krimp(p3, p2, boog_afronding)
    c3_out = schuif_langs_boog(p3, +d_boog)
    c4_in = schuif_langs_boog(p4, -d_boog)
    c4_out = krimp(p4, p5, boog_afronding)

    return " ".join([
        f"M {c0_out[0]:.3f},{c0_out[1]:.3f}",
        f"L {c1_in[0]:.3f},{c1_in[1]:.3f}",
        f"Q {p1[0]:.3f},{p1[1]:.3f} {c1_out[0]:.3f},{c1_out[1]:.3f}",
        f"L {c2_in[0]:.3f},{c2_in[1]:.3f}",
        f"Q {p2[0]:.3f},{p2[1]:.3f} {c2_out[0]:.3f},{c2_out[1]:.3f}",
        f"L {c3_in[0]:.3f},{c3_in[1]:.3f}",
        f"Q {p3[0]:.3f},{p3[1]:.3f} {c3_out[0]:.3f},{c3_out[1]:.3f}",
        f"A {boog_r:.3f},{boog_r:.3f} 0 0,1 {c4_in[0]:.3f},{c4_in[1]:.3f}",
        f"Q {p4[0]:.3f},{p4[1]:.3f} {c4_out[0]:.3f},{c4_out[1]:.3f}",
        f"L {c5_in[0]:.3f},{c5_in[1]:.3f}",
        f"Q {p5[0]:.3f},{p5[1]:.3f} {c5_out[0]:.3f},{c5_out[1]:.3f}",
        f"L {c0_in[0]:.3f},{c0_in[1]:.3f}",
        f"Q {p0[0]:.3f},{p0[1]:.3f} {c0_out[0]:.3f},{c0_out[1]:.3f}",
        "Z",
    ])


def bal_paden(cx=CX, cy=CY, scale=SCALE, naad_factor=1.0) -> list[str]:
    r_bal = 316.0 * scale
    r_pent = 108.0 * scale
    r_naad_eind = 228.0 * scale
    naad_half = 11.5 * scale * naad_factor
    afronding = 13.0 * scale
    boog_afronding = 9.0 * scale
    buiten_hoek = math.radians(56.0)
    hoeken = [math.radians(-90.0 + k * 72.0) for k in range(5)]
    paden = []

    for k in range(5):
        a_links = hoeken[k]
        a_rechts = hoeken[(k + 1) % 5]
        ul = (math.cos(a_links), math.sin(a_links))
        ur = (math.cos(a_rechts), math.sin(a_rechts))
        nl = (-ul[1], ul[0])
        nr = (ur[1], -ur[0])

        vl = (cx + r_pent * ul[0], cy + r_pent * ul[1])
        vr = (cx + r_pent * ur[0], cy + r_pent * ur[1])
        zij_dir = (vr[0] - vl[0], vr[1] - vl[1])
        zij_len = math.hypot(zij_dir[0], zij_dir[1])
        mid_a = a_links + math.radians(36.0)
        zij_norm = (math.cos(mid_a), math.sin(mid_a))
        pent_lijn_p = (vl[0] + zij_norm[0] * naad_half, vl[1] + zij_norm[1] * naad_half)
        pent_lijn_d = (zij_dir[0] / zij_len, zij_dir[1] / zij_len)

        naad_l_p = (cx + nl[0] * naad_half, cy + nl[1] * naad_half)
        naad_r_p = (cx + nr[0] * naad_half, cy + nr[1] * naad_half)

        p0 = lijn_snijpunt(pent_lijn_p, pent_lijn_d, naad_l_p, ul)
        p1 = lijn_snijpunt(pent_lijn_p, pent_lijn_d, naad_r_p, ur)

        split_l = (cx + r_naad_eind * ul[0], cy + r_naad_eind * ul[1])
        split_r = (cx + r_naad_eind * ur[0], cy + r_naad_eind * ur[1])

        d_buiten_l = (math.cos(a_links + buiten_hoek), math.sin(a_links + buiten_hoek))
        n_buiten_l = (-d_buiten_l[1], d_buiten_l[0])
        buiten_l_p = (split_l[0] + n_buiten_l[0] * naad_half, split_l[1] + n_buiten_l[1] * naad_half)

        d_buiten_r = (math.cos(a_rechts - buiten_hoek), math.sin(a_rechts - buiten_hoek))
        n_buiten_r = (d_buiten_r[1], -d_buiten_r[0])
        buiten_r_p = (split_r[0] + n_buiten_r[0] * naad_half, split_r[1] + n_buiten_r[1] * naad_half)

        p5 = lijn_snijpunt(naad_l_p, ul, buiten_l_p, d_buiten_l)
        p2 = lijn_snijpunt(naad_r_p, ur, buiten_r_p, d_buiten_r)

        p4 = cirkel_snijpunt(buiten_l_p, d_buiten_l, cx, cy, r_bal)
        p3 = cirkel_snijpunt(buiten_r_p, d_buiten_r, cx, cy, r_bal)

        paden.append(afgerond_paneel_pad([p1, p0, p5, p4, p3, p2], cx, cy, r_bal, afronding, boog_afronding))
    return paden


def kern_pad(cx=CX, cy=CY, scale=SCALE) -> str:
    r_kern = (108.0 - 11.5 / math.cos(math.radians(36.0))) * scale
    hoeken = [math.radians(-90.0 + k * 72.0) for k in range(5)]
    pts = [(cx + r_kern * math.cos(a), cy + r_kern * math.sin(a)) for a in hoeken]
    afronding = 12.0 * scale

    parts = []
    for i in range(5):
        prev_p = pts[(i - 1) % 5]
        cur_p = pts[i]
        next_p = pts[(i + 1) % 5]
        c_in = krimp(cur_p, prev_p, afronding)
        c_out = krimp(cur_p, next_p, afronding)
        if i == 0:
            parts.append(f"M {c_out[0]:.3f},{c_out[1]:.3f}")
        else:
            parts.append(f"L {c_in[0]:.3f},{c_in[1]:.3f}")
            parts.append(f"Q {cur_p[0]:.3f},{cur_p[1]:.3f} {c_out[0]:.3f},{c_out[1]:.3f}")
    c0_in = krimp(pts[0], pts[-1], afronding)
    c0_out = krimp(pts[0], pts[1], afronding)
    parts.append(f"L {c0_in[0]:.3f},{c0_in[1]:.3f}")
    parts.append(f"Q {pts[0][0]:.3f},{pts[0][1]:.3f} {c0_out[0]:.3f},{c0_out[1]:.3f}")
    parts.append("Z")
    return " ".join(parts)


def maak_background_xml() -> str:
    return '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Diep donkerblauw verloop (zelfde basis als het iOS 27-icoon) -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="54"
                android:startY="12"
                android:endX="54"
                android:endY="96"
                android:type="linear">
                <item android:color="#FF1E3560" android:offset="0.0" />
                <item android:color="#FF101F3C" android:offset="0.55" />
                <item android:color="#FF070F1F" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- Zachte bovenbelichting voor diepte -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:centerX="54"
                android:centerY="20"
                android:gradientRadius="48"
                android:type="radial">
                <item android:color="#2E4A84E8" android:offset="0.0" />
                <item android:color="#004A84E8" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''


def maak_foreground_xml() -> str:
    bal_list = bal_paden()
    bal_combined = " ".join(bal_list)
    kern = kern_pad()
    ring = ring_pad(CX, CY, R_RING_UIT, R_RING_IN)
    schijf = cirkel_pad(CX, CY, R_SCHIJF, sweep=0)
    gloed = cirkel_pad(CX, CY, 34.0, sweep=0)
    ring_buiten = cirkel_pad(CX, CY, R_RING_UIT - 0.25, sweep=0)
    ring_binnen = cirkel_pad(CX, CY, R_RING_IN + 0.25, sweep=0)

    return f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Zachte blauwe schaduwgloed achter de glazen ring -->
    <path android:pathData="{gloed}">
        <aapt:attr name="android:fillColor">
            <gradient
                android:centerX="54"
                android:centerY="54"
                android:gradientRadius="34"
                android:type="radial">
                <item android:color="#001872F0" android:offset="0.68" />
                <item android:color="#661D84FF" android:offset="0.84" />
                <item android:color="#221872F0" android:offset="0.93" />
                <item android:color="#001872F0" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Laag 4: Donkere bolschijf achter de bal (sluit aan onder de ring) -->
    <path android:pathData="{schijf}">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="54"
                android:startY="28"
                android:endX="54"
                android:endY="80"
                android:type="linear">
                <item android:color="#FF132444" android:offset="0.0" />
                <item android:color="#FF091326" android:offset="0.65" />
                <item android:color="#FF050B16" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Laag 3: Krachtige glazen accentring met lichtval van boven -->
    <path
        android:fillType="evenOdd"
        android:pathData="{ring}">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="54"
                android:startY="25"
                android:endX="54"
                android:endY="83"
                android:type="linear">
                <item android:color="#FF42B8FF" android:offset="0.0" />
                <item android:color="#FF1682FF" android:offset="0.45" />
                <item android:color="#FF0664F2" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- Scherpe glansrand op buiten- en binnenrand van de ring (zoals iOS 27 specular) -->
    <path
        android:fillColor="#00000000"
        android:pathData="{ring_buiten}"
        android:strokeWidth="0.6">
        <aapt:attr name="android:strokeColor">
            <gradient
                android:startX="54"
                android:startY="25"
                android:endX="54"
                android:endY="83"
                android:type="linear">
                <item android:color="#CC9EE2FF" android:offset="0.0" />
                <item android:color="#2866B8FF" android:offset="0.45" />
                <item android:color="#664AA4FF" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
    <path
        android:fillColor="#00000000"
        android:pathData="{ring_binnen}"
        android:strokeWidth="0.45">
        <aapt:attr name="android:strokeColor">
            <gradient
                android:startX="54"
                android:startY="28.6"
                android:endX="54"
                android:endY="79.4"
                android:type="linear">
                <item android:color="#AA80D4FF" android:offset="0.0" />
                <item android:color="#1A4098FF" android:offset="0.5" />
                <item android:color="#4D3D94FF" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Subtiele slagschaduw onder de zwevende vlakken en middenvijfhoek -->
    <group android:translateY="0.65">
        <path
            android:fillColor="#5502060E"
            android:pathData="{kern}" />
        <path
            android:fillColor="#5502060E"
            android:pathData="{bal_combined}" />
    </group>

    <!-- Laag 2: Saffierblauwe glazen middenvijfhoek -->
    <path android:pathData="{kern}">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="54"
                android:startY="46.5"
                android:endX="54"
                android:endY="61.0"
                android:type="linear">
                <item android:color="#FF1E58A8" android:offset="0.0" />
                <item android:color="#FF10346A" android:offset="0.58" />
                <item android:color="#FF091E42" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
    <path
        android:fillColor="#00000000"
        android:pathData="{kern}"
        android:strokeWidth="0.45">
        <aapt:attr name="android:strokeColor">
            <gradient
                android:startX="54"
                android:startY="46.5"
                android:endX="54"
                android:endY="61.0"
                android:type="linear">
                <item android:color="#A874B8FF" android:offset="0.0" />
                <item android:color="#1A3B7AD6" android:offset="0.5" />
                <item android:color="#664C8EE0" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>

    <!-- Laag 1: 5 scherpe witte voetbalvlakken met subtiel glasverloop -->
    <path android:pathData="{bal_combined}">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="54"
                android:startY="30"
                android:endX="54"
                android:endY="78"
                android:type="linear">
                <item android:color="#FFFFFFFF" android:offset="0.0" />
                <item android:color="#FFF5F8FD" android:offset="0.65" />
                <item android:color="#FFE4ECF8" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
    <path
        android:fillColor="#00000000"
        android:pathData="{bal_combined}"
        android:strokeWidth="0.35">
        <aapt:attr name="android:strokeColor">
            <gradient
                android:startX="54"
                android:startY="30"
                android:endX="54"
                android:endY="78"
                android:type="linear">
                <item android:color="#EEFFFFFF" android:offset="0.0" />
                <item android:color="#22FFFFFF" android:offset="0.55" />
                <item android:color="#88FFFFFF" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''


def maak_monochrome_xml() -> str:
    bal_combined = " ".join(bal_paden())
    ring = ring_pad(CX, CY, R_RING_UIT, R_RING_IN)
    return f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Monochrome versie voor Android 13+ Material You thema-iconen (ring + 5 vlakken) -->
    <path
        android:fillColor="#FF000000"
        android:fillType="evenOdd"
        android:pathData="{ring}" />
    <path
        android:fillColor="#FF000000"
        android:pathData="{bal_combined}" />
</vector>
'''


def maak_melding_xml() -> str:
    # 24dp statusbalk-icoon op 24x24 viewport (straal buitenring 10.5 -> nette 1.5dp marge rondom).
    s = 10.5 / 387.0
    bal_combined = " ".join(bal_paden(cx=12.0, cy=12.0, scale=s, naad_factor=1.35))
    ring = ring_pad(12.0, 12.0, 387.0 * s, 336.0 * s)
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Klein meldingsicoon (statusbalk): zelfde ring en 5 voetbalvlakken als het app-icoon, op 24 dp. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:fillType="evenOdd"
        android:pathData="{ring}" />
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="{bal_combined}" />
</vector>
'''


def main() -> None:
    DRAWABLE.mkdir(parents=True, exist_ok=True)
    bestanden = [
        ("ic_launcher_background.xml", maak_background_xml()),
        ("ic_launcher_foreground.xml", maak_foreground_xml()),
        ("ic_launcher_monochrome.xml", maak_monochrome_xml()),
        ("ic_melding.xml", maak_melding_xml()),
    ]
    for naam, inhoud in bestanden:
        pad = DRAWABLE / naam
        pad.write_text(inhoud, encoding="utf-8")
        print(f"Gemaakt: {pad.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
