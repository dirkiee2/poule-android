# Status Android-app (`dirkiee2/poule-android`)

*Bijgewerkt: 11 december 2026 — branch `fase-1/basisapp` (Pull Request #1).*

## Waar we nu staan

- **Fase 0 (klaar & op `main`):**
  - Openbare repository `dirkiee2/poule-android` aangemaakt (gratis Linux-bouwminuten; raakt het budget van `poule-app` niet).
  - Voorbereiding in `poule-app` (PR #92: `firestore.rules` voor Android-push, `appbericht.mjs`, `fcm.mjs`, `hulp.mjs`) is samengevoegd.
  - Material You-thema (standaard *Telefoonkleuren* + de 7 poulekleuren), adaptief + monochroom app-icoon, `kern/punten.mjs`-koppeling (242 `golden.json`-gevallen), `tools/check_material.py` en beide GitHub-bouwtaken (`android.yml` en `android-distribute.yml`) staan klaar.
- **Fase 1 (klaar op branch `fase-1/basisapp`, PR #1 groen getest, nog niet samengevoegd):**
  - Volledige rekenkern via `kern/punten.mjs` (`PouleKern.kt` + `makeScoring`) en Nederlandse tijd (`Tijd.kt`, incl. uitgestelde en gestaakte wedstrijden).
  - Inloggen (Google Credential Manager + e-mail/wachtwoord), eenmalig naam koppelen (`players/<naam>` + `users/<uid>`), echte Firestore-koppeling (offline cache, 14-dagen-spaarregel, automatisch opslaan naar `preds` + `matchpreds` + `predstatus`) én Proefmodus.
  - Alle 4 hoofdtabbladen (**Thuis**, **Ronde**, **Stand**, **Competitie**) en **Instellingen** (profielfoto, bijnaam, lievelingsclub, Material You-thema/kleuren, starttabblad, snel invullen, meldingsschakelaars, Claude-privacy).
  - Alle 16 tests, `check_material.py --strict` en de 7 Material You-schermafbeeldingen zijn op GitHub groen geslaagd.
- **Eenmalige instellingen (allemaal klaar):**
  - Android-app (`nl.tweededivisiepoule.app`) met SHA-1 toegevoegd in Firebase; `firestore.rules` gepubliceerd.
  - Firebase App Distribution aangezet met testgroep `vrienden` (er is nog **geen** versie/mail verstuurd).
  - Ondertekensleutel (`poule-release.jks`) aangemaakt op Windows en alle **8 GitHub-geheimen** staan goed ingesteld (`GOOGLE_SERVICES_JSON`, `POULE_SPELERS`, `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `FIREBASE_APP_ID`, `FIREBASE_SA` met rol *Firebase App Distribution Admin*).

---

## Wat er nu direct kan gebeuren

1. **PR #1 samenvoegen naar `main`** op `dirkiee2/poule-android`.
2. **Eerste versie verspreiden (op het moment dat jij wilt):** op GitHub naar **Actions → Naar vrienden (Firebase App Distribution) → Run workflow**. Dan krijgen de testers in de groep `vrienden` hun uitnodigingsmail en kunnen ze de app direct installeren en testen (inclusief inloggen met Google).

---

## Wat er nog gebouwd moet worden

### Fase 2 — Verdieping, grafieken & gezelligheid
- **Zoeken (`SearchBar`):** echt doorzoeken van deelnemers (ook bijnamen), clubs, voetballers en wedstrijden/rondes met snelle tik-chips.
- **Detailpagina's en vensters:**
  - **Wedstrijdverslag** (`ModalBottomSheet`): tijdlijn, opstelling op voetbalveld, statistieken en Eyecons-video's in de app.
  - **Clubpagina** (Overzicht / Uitslagen / Programma / Selectie + gecachte clublogo's via `webadres/logos/<slug>.png`), **Voetballerpagina** en **Deelnemerpagina** (met ringgrafiek van voorspellingen en *Vergelijk met mij*).
- **Gezelligheid & verhalen:**
  - Reacties bij begonnen wedstrijden (emoji's en opmerkingen) + melden/verbergen.
  - Head-to-head vergelijken, *Verloop van de ronde* (grafiek), Statistieken & Weetjes (incl. Luck-index).
  - Nieuws (`season/nieuws`), Terugblik (rijk artikel met blokken) & Voorbeschouwing, *Jouw ronde*, Seizoensprijzen en *Jouw seizoen* (verhalen + delen als plaatje).
  - Zwevende Material 3 live-balk boven de navigatiebalk tijdens live wedstrijden.

### Fase 3 — Typisch Android: pushmeldingen, widgets & live-melding
- **Pushmeldingen (FCM):** toestemming vragen, aanmelden in `pushapp/<token>` (`platform: "android"`), meldingen gegroepeerd per ronde/kanaal, actieknoppen **Invullen** en **Herinner me over 1 uur**, en klikken op een melding of weblink opent direct het juiste scherm.
- **Startscherm-widgets (Jetpack Glance in Material You):** *Volgende ronde*, *Jouw stand* en *Wedstrijd van de Dag*.
- **Live scorebord op het vergrendelscherm:** doorlopende melding op speeldagen met tussenstanden en jouw voorlopige punten (op Android 16 als echte *Live Update*).
- **Crashmelder:** stuurt vastlopers via `poule-hulp` (`POST /fout`, `bron: "android"`) naar `beheer/fouten` (en in `poule-app/public/app.js` het label `'Android-app'` toevoegen naast `'iPhone-app'`/`'Webapp'`).
