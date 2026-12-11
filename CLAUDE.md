# Tweede Divisie Poule — Android-app: uitleg voor AI-assistenten

Native Android-app (Kotlin + Jetpack Compose + Material 3 Expressive) naast de webapp (`dirkiee2/poule-app`) en iPhone-app (`dirkiee2/poule-ios`).
**Dirk** is de eigenaar. Hij is geen programmeur: **praat Nederlands met hem, leg dingen simpel uit en houd technische details kort.**

Het volledige plan staat in de privé-repository `dirkiee2/poule-app`: `docs/superpowers/plans/2026-12-11-android-app.md`.
Daar staan ook de webapp, de database-regels (`firestore.rules`), de meldingentaak en het database-overzicht (`CLAUDE.md`).

## Spelregels (altijd)
1. **Openbare repository:** zet er **nooit** persoonlijke gegevens in — geen echte namen, e-mailadressen, clublogo's, voorspellingen, foto's of echte back-ups. Alle proef- en testgegevens gebruiken verzonnen namen (*"Speler 1"* t/m *"Speler 8"*, *"Jan Jansen"*, *"Thuisclub"*).
2. **Geen geheimen in git:** `app/google-services.json`, `app/src/main/assets/poule_instellingen.json` en `*.jks`/`*.keystore` staan in `.gitignore` en komen pas bij de release-bouw uit GitHub Secrets via `scripts/instellen.py`.
3. **Echte APK nooit openbaar:** `android.yml` bouwt alleen de proef-debug-APK (zonder Firebase-geheimen). Alleen de handmatige taak `android-distribute.yml` bouwt een ondertekende release-APK en stuurt die rechtstreeks naar **Firebase App Distribution** (groep `vrienden`).
4. **Geen Beheer in Android v1:** Dirk doet het beheer op iPhone of web. De Android-app richt zich volledig op spelers.
5. **Vormgeving — Google Material You / Material 3 Expressive:**
   - Gebruik altijd tonale oppervlakken uit `MaterialTheme.colorScheme` (`surface` -> `surfaceContainerLow` -> `surfaceContainer` -> `surfaceContainerHigh` -> `surfaceContainerHighest`) en `LocalPouleKleuren` voor semantische poulekleuren.
   - Standaardkleur op Android 12+ is **Telefoonkleuren** (Dynamic Color). De 7 poule-accentkleuren genereren een volledig Material You HCT-palet via `maakMaterialYouSchema`.
   - Gebruik Material 3 (`MaterialTheme`), Edge-to-Edge en Predictive Back (klaar voor M3 Expressive zodra compileSdk 37 beschikbaar is).
   - `python3 tools/check_material.py --strict` moet altijd schoon slagen.
6. **Nederlands:** alle teksten in de app in gewoon Nederlands (geen Engelse woorden).
7. **Puntentelling:** `kern/punten.mjs` is een letterlijke kopie van `scripts/punten.mjs` uit `poule-app` en wordt direct uitgevoerd door `PouleKern` via Mozilla Rhino. Nooit los overtypen in Kotlin; `PouleKernTest` controleert alle gevallen uit `kern/fixtures/golden.json`.

## Bouwen en testen
```bash
python3 tools/check_material.py --strict
./gradlew testDebugUnitTest recordRoborazziDebug
./gradlew assembleDebug
```
- Schermafbeeldingen (Roborazzi, zonder emulator) komen in `app/build/outputs/roborazzi/`.
- Pakketnaam: `nl.tweededivisiepoule.app`, `minSdk = 29` (Android 10), `compileSdk = 36` / `targetSdk = 36` (Android 16).

## Opbouw (Fase 0 t/m 3 en daarna)
| Pad | Wat |
|---|---|
| `kern/punten.mjs`, `kern/fixtures/golden.json` | Enige bron van waarheid voor de puntentelling + 242 testgevallen (alleen verzonnen namen). |
| `app/.../kern/PouleKern.kt`, `Instellingen.kt` | Voert `kern/punten.mjs` uit via Mozilla Rhino (incl. `overzichtJson` voor `makeScoring`); leest optioneel `assets/poule_instellingen.json`. |
| `app/.../model/Modellen.kt`, `Tijd.kt` | Gegevensmodellen (`Wedstrijd`, `Ronde`, `Voorspelling`, `LiveStand`, `StandRij`, `ClubRij`, `Topscorer`, `SpelerProfiel`) en Nederlandse tijd (`Europe/Amsterdam`, aftrap/slot/uitgesteld/gestaakt). |
| `app/.../data/SessieBeheer.kt`, `PouleState.kt`, `Proefdata.kt` | Inloggen (Google Credential Manager + e-mail), eenmalig koppelen, echte Firestore-koppeling (offline cache, 14-dagen-spaarregel, automatisch opslaan naar `preds` + `matchpreds` + `predstatus`) en Proefmodus. |
| `app/.../ui/theme/PouleKleuren.kt`, `PouleVormen.kt`, `PouleTheme.kt` | Material You-thema (Dynamic Color + 7 HCT-accentpaletten + semantische kleuren + vormen/typografie). |
| `app/.../ui/AppShell.kt`, `Componenten.kt`, `LoginScherm.kt`, `ThuisScherm.kt`, `RondeScherm.kt`, `StandScherm.kt`, `CompetitieScherm.kt`, `InstellingenScherm.kt` | Alle 4 hoofdtabbladen, Inloggen/Koppelen en Instellingen in Material You. |
| `app/.../data/TekstGegevens.kt`, `VerloopGegevens.kt`, `StatistiekGegevens.kt`, `SeizoenGegevens.kt`, `VerslagGegevens.kt`, `SpelerGegevens.kt`, `DeelnemerGegevens.kt`, `ReactieGegevens.kt` | Fase 2: teksten van Claude (terugblik, voorbeschouwing, jouw ronde, prijzen), nieuws, live-balk, verloop van de ronde, statistieken/weetjes/Luck-index, *Jouw seizoen*, verslagen, voetballers, deelnemers en reacties. Zware berekeningen in één Rhino-sessie via `PouleState.metKern` en op de achtergrond (`produceState` + `Dispatchers.Default`). |
| `app/.../ui/Navigatie.kt`, `Bouwstenen.kt`, `ZoekScherm.kt`, `VerslagVenster.kt`, `ClubPagina.kt`, `VoetballerPagina.kt`, `DeelnemerPagina.kt`, `DeelnemerRondePagina.kt`, `ReactieVenster.kt`, `VergelijkPagina.kt`, `VerloopKaart.kt`, `StatistiekSchermen.kt`, `TekstSchermen.kt`, `SeizoenVerhaal.kt`, `LiveBalk.kt` | Fase 2: pagina's (`Pagina`) en vensters (`Venster`, `ModalBottomSheet` met terug-stapel), zoeken, grafieken, verhalen en de zwevende live-balk. Delen als plaatje via `FileProvider` (`res/xml/bestanden.xml`). |
| `app/.../melding/` (`Meldingen`, `PouleBerichtDienst`, `Registratie`, `LaterOntvanger`, `LiveScorebord`, `LinkVerzoek`) | Fase 3: pushmeldingen. De server stuurt Android **alleen gegevens** (`scripts/appbericht.mjs` in poule-app, `platform: 'android'`); de app maakt de melding zelf (kanalen, groep per ronde, knoppen). Toestel in `pushapp/<token>`, live scorebord in `liveact/<token>` met `start: 'android'` (`cloudflare/liveact.mjs`, `soort: 'scorebord'`). Afmelden bij uitloggen gebeurt vóór het uitloggen. |
| `app/.../widget/`, `data/WidgetGegevens.kt`, `res/xml/widget_*.xml` | Fase 3: Glance-widgets *Volgende ronde*, *Jouw stand*, *Wedstrijd van de Dag*; de app bewaart `WidgetGegevens` op het toestel, de widgets lezen alleen dat. |
| `app/.../fout/Foutmelder.kt` | Fase 3: crashmelder (laatste 20 stappen uit `Navigatie`, `POST <hulpUrl>/fout` met `bron: 'android'`). |
| `app/.../ui/ClubLogos.kt` (`ClubEmbleem` in `Componenten.kt`) | Clublogo's van de website (`<webadres>/logos/<slug>.png`, `slug` zoals de webapp), 30 dagen in `cacheDir/logos`; anders beginletters. Logo's zelf nooit in deze repository. |
| App Links (`AndroidManifest.xml`, `pouleHost` in `app/build.gradle.kts`) | `https://<webadres>/` en `/index.html` openen de app (`LinkVerzoek.vanUri`). Host uit `poule_instellingen.json`, anders `poule.invalid`. Firebase Hosting maakt `/.well-known/assetlinks.json` zelf uit de SHA-256-vingerafdrukken van de Android-app in de Firebase-console (een eigen bestand wordt genegeerd); de vingerafdruk staat in de samenvatting van `android-distribute.yml`. |
| `scripts/instellen.py` | Zet `GOOGLE_SERVICES_JSON` en `POULE_SPELERS` klaar voor de release-bouw. |
| `tools/check_material.py` | Bewaakt Material You-kleurgebruik, Material 3-imports, Nederlands en privacy. |
| `.github/workflows/android.yml` | Automatische controle, tests, schermafbeeldingen en debug-APK bij elke push. |
| `.github/workflows/android-distribute.yml` | Handmatige release-bouw en verspreiding via Firebase App Distribution (groep `ik` of `vrienden`); controleert dat `punten.mjs` en de instellingen in de .apk zitten en toont de SHA-256-vingerafdruk. |
