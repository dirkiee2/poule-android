# Status Android-app (`dirkiee2/poule-android`)

*Bijgewerkt: 11 december 2026 — branch `fase-2/verdieping`.*

## Waar we nu staan

- **Fase 0 (klaar & op `main`):**
  - Openbare repository `dirkiee2/poule-android` aangemaakt (gratis Linux-bouwminuten; raakt het budget van `poule-app` niet).
  - Voorbereiding in `poule-app` (PR #92: `firestore.rules` voor Android-push, `appbericht.mjs`, `fcm.mjs`, `hulp.mjs`) is samengevoegd.
  - Material You-thema (standaard *Telefoonkleuren* + de 7 poulekleuren), adaptief + monochroom app-icoon, `kern/punten.mjs`-koppeling (242 `golden.json`-gevallen), `tools/check_material.py` en beide GitHub-bouwtaken (`android.yml` en `android-distribute.yml`) staan klaar.
- **Fase 1 (klaar & op `main`, PR #1 samengevoegd):**
  - Volledige rekenkern via `kern/punten.mjs` (`PouleKern.kt` + `makeScoring`) en Nederlandse tijd (`Tijd.kt`, incl. uitgestelde en gestaakte wedstrijden).
  - Inloggen (Google Credential Manager + e-mail/wachtwoord), eenmalig naam koppelen (`players/<naam>` + `users/<uid>`), echte Firestore-koppeling (offline cache, 14-dagen-spaarregel, automatisch opslaan naar `preds` + `matchpreds` + `predstatus`) én Proefmodus.
  - Alle 4 hoofdtabbladen (**Thuis**, **Ronde**, **Stand**, **Competitie**) en **Instellingen** (profielfoto, bijnaam, lievelingsclub, Material You-thema/kleuren, starttabblad, snel invullen, meldingsschakelaars, Claude-privacy).
  - Alle 16 tests, `check_material.py --strict` en de 7 Material You-schermafbeeldingen zijn op GitHub groen geslaagd.
- **Fase 2 (gebouwd op branch `fase-2/verdieping`, nog niet samengevoegd):**
  - Zoeken (deelnemers ook op bijnaam, clubs, voetballers, wedstrijden) en een terugknop-stapel voor pagina's en vensters (`Navigatie.kt`).
  - Wedstrijdverslag (tijdlijn, opstelling op een veld, statistieken, Eyecons-video), Club-, Voetballer- en Deelnemerpagina (ringgrafiek, *Vergelijk met mij*), Deelnemer per ronde.
  - Reacties (emoji's en opmerkingen, melden via `poule-hulp`, deelnemers verbergen), Head-to-head, *Verloop van de ronde*, Statistieken & Weetjes (met Luck-index).
  - Nieuws, Terugblik (met blokken) & Voorbeschouwing, *Jouw ronde*, Vorige ronde, Seizoensprijzen, *Jouw seizoen* (verhalen, delen als plaatje) en de zwevende live-balk.
  - Thuis volgt dezelfde volgorde van kaarten als de iPhone-app.
  - Proefmodus heeft verzonnen teksten (terugblik, voorbeschouwing, jouw ronde, nieuws, prijzen); 11 nieuwe schermafbeeldingen (`FaseTweeScreenshotTest`) en `TekstGegevensTest`.
  - Nog niet gedaan uit het plan: echte clublogo's (`webadres/logos/<slug>.png`); de app toont nu de beginletters van de club.
- **Eenmalige instellingen (allemaal klaar):**
  - Android-app (`nl.tweededivisiepoule.app`) met SHA-1 toegevoegd in Firebase; `firestore.rules` gepubliceerd.
  - Firebase App Distribution aangezet met testgroep `vrienden` (er is nog **geen** versie/mail verstuurd).
  - Ondertekensleutel (`poule-release.jks`) aangemaakt op Windows en alle **8 GitHub-geheimen** staan goed ingesteld (`GOOGLE_SERVICES_JSON`, `POULE_SPELERS`, `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `FIREBASE_APP_ID`, `FIREBASE_SA` met rol *Firebase App Distribution Admin*).

---

## Wat er nu direct kan gebeuren

1. **Fase 2 nakijken en samenvoegen** (branch `fase-2/verdieping`).
2. **Eerste versie verspreiden: pas als Dirk zegt dat we klaar zijn.** Dan: op GitHub naar **Actions → Naar Firebase App Distribution → Run workflow** en kies groep **`ik`** (om eerst zelf in de Pixel-emulator te testen) of **`vrienden`**.

---

## Wat er nog gebouwd moet worden

### Fase 2 — Verdieping, grafieken & gezelligheid
- Gebouwd (zie hierboven). Over: clublogo's.

### Fase 3 — Typisch Android: pushmeldingen, widgets & live-melding
- **Pushmeldingen (FCM):** toestemming vragen, aanmelden in `pushapp/<token>` (`platform: "android"`), meldingen gegroepeerd per ronde/kanaal, actieknoppen **Invullen** en **Herinner me over 1 uur**, en klikken op een melding of weblink opent direct het juiste scherm.
- **Startscherm-widgets (Jetpack Glance in Material You):** *Volgende ronde*, *Jouw stand* en *Wedstrijd van de Dag*.
- **Live scorebord op het vergrendelscherm:** doorlopende melding op speeldagen met tussenstanden en jouw voorlopige punten (op Android 16 als echte *Live Update*).
- **Crashmelder:** stuurt vastlopers via `poule-hulp` (`POST /fout`, `bron: "android"`) naar `beheer/fouten` (en in `poule-app/public/app.js` het label `'Android-app'` toevoegen naast `'iPhone-app'`/`'Webapp'`).
