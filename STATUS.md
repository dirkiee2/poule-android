# Status Android-app (`dirkiee2/poule-android`)

*Bijgewerkt: 11 december 2026 — branch `gelijk/thuis-instellingen`.*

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
- **Fase 2 (klaar & op `main`, PR #2 samengevoegd; testversie naar groep `ik` verstuurd):**
  - Zoeken (deelnemers ook op bijnaam, clubs, voetballers, wedstrijden) en een terugknop-stapel voor pagina's en vensters (`Navigatie.kt`).
  - Wedstrijdverslag (tijdlijn, opstelling op een veld, statistieken, Eyecons-video), Club-, Voetballer- en Deelnemerpagina (ringgrafiek, *Vergelijk met mij*), Deelnemer per ronde.
  - Reacties (emoji's en opmerkingen, melden via `poule-hulp`, deelnemers verbergen), Head-to-head, *Verloop van de ronde*, Statistieken & Weetjes (met Luck-index).
  - Nieuws, Terugblik (met blokken) & Voorbeschouwing, *Jouw ronde*, Vorige ronde, Seizoensprijzen, *Jouw seizoen* (verhalen, delen als plaatje) en de zwevende live-balk.
  - Thuis volgt dezelfde volgorde van kaarten als de iPhone-app.
  - Proefmodus heeft verzonnen teksten (terugblik, voorbeschouwing, jouw ronde, nieuws, prijzen); 11 nieuwe schermafbeeldingen (`FaseTweeScreenshotTest`) en `TekstGegevensTest`.
- **Fase 3 (gebouwd op branch `fase-3/android-eigen`, nog niet samengevoegd):**
  - Pushmeldingen (FCM, `melding/`): toestemming vragen, aanmelden in `pushapp/<token>` (`platform: 'android'`, afmelden bij uitloggen), vier kanalen (Herinneringen, Live doelpunten, Ronde/terugblik/prijzen, Live scorebord), gegroepeerd per ronde of wedstrijd, knoppen **Invullen** en **Herinner me over 1 uur**, tikken opent het juiste scherm (`LinkVerzoek`, ook `poule://…`).
  - Live scorebord op het vergrendelscherm (`LiveScorebord`): doorlopende stille melding met tussenstanden, jouw punten en plek, lopende klok; op Android 16 als *Live Update*. Aan/uit in Instellingen → Meldingen.
  - Widgets (Jetpack Glance, Material You): *Volgende ronde*, *Jouw stand* en *Wedstrijd van de Dag* (`widget/`, gegevens uit `WidgetGegevens`).
  - Crashmelder (`fout/Foutmelder`): bij vastlopen meteen bewaren, bij de volgende start excuus + melding naar `poule-hulp` (`bron: 'android'`).
  - **Hoort bij een wijziging in `poule-app`** (eigen pull request): Android krijgt alleen gegevens in de melding (`appbericht.mjs`, `fcm.mjs`, `meldingen.mjs`, `hulp.mjs`), het live scorebord komt uit `cloudflare/liveact.mjs` (`start: 'android'`), en Beheer noemt Android-toestellen en -crashes "Android-app". Geen nieuwe `firestore.rules`.
  - Tests: `FaseDrieTest` (meldingen met knoppen en groep, links, scorebord, widgets, crashmelder).
- **Na fase 3 (branch `fase-4/logos-en-links`):**
  - Echte clublogo's (`ui/ClubLogos.kt`, `ClubEmbleem`): van de website (`<webadres>/logos/<slug>.png`, zelfde `slug` als de webapp), 30 dagen op het toestel bewaard; zonder logo of verbinding de beginletters. De logo's staan dus niet in deze openbare repository.
  - Weblinks direct in de app (App Links): `https://<webadres>/?tab=…` (alleen `/` en `/index.html`) opent de app op het juiste scherm. De host komt bij het bouwen uit `poule_instellingen.json` (`pouleHost` in `build.gradle.kts`). **Werkt pas als** de SHA-256-vingerafdruk van de ondertekensleutel in de Firebase-console staat (Projectinstellingen → Android-app → Vingerafdruk toevoegen). Firebase Hosting maakt `/.well-known/assetlinks.json` daar zelf van; een eigen bestand in `poule-app` wordt genegeerd. De vingerafdruk staat na elke verspreiding in de samenvatting van de taak *Naar Firebase App Distribution*.
  - Tests: `LogoEnLinkTest`, `AppBestandenTest` (puntentelling zit echt in de app; de verspreidtaak weigert ook een .apk zonder `punten.mjs`).
- **Gelijk met de iPhone-app (alleen schermen voor deelnemers; Beheer blijft in de iPhone-app en de webapp):** per scherm een eigen pull request.
  - **Thuis** (`ThuisKaarten.kt`): dezelfde kaarten en teksten als de iPhone-app: *Nu bezig* (stand, minuut/rust, jouw voorlopige punten), *Volgende ronde* (aftellen, voortgangsrondje, Invullen/Bekijk je voorspellingen, Wedstrijd van de Dag, wie al klaar is), *Klassement* (plek, afstand, top 3, Hele klassement), inhaalwedstrijden; volgorde tijdens een lopende ronde zoals op de iPhone.
  - **Instellingen**: Account bovenaan (Deelnemer, E-mailadres, *Wil je uitloggen?*, **Account verwijderen** via `poule-hulp` `POST /verwijder`, met opnieuw inloggen en *Ook mijn voorspellingen wissen*), *Openen op* met *Laatst gebruikte tabblad*, bijnaam hooguit 20 tekens, de 7 meldingssoorten met uitleg, *Verborgen deelnemers* met *Toon weer*, *Over de app* met versie.
  - Opgelost: de schakelaar *Ronde klaar* bewaarde onder `rondeKlaar`, maar de meldingentaak leest `uitslag`; nu `uitslag` (zoals webapp en iPhone).
  - **Ronde** (`RondeScherm.kt`, `RondeKaarten.kt`, `RondePlaatje.kt`, `data/RondeGegevens.kt`): aftelling met *x wedstrijden open ↓* (springt naar het eerste lege vakje) en *Alles ingevuld en opgeslagen*, *n van 8 klaar* met wie nog moet, open wedstrijden met dezelfde aftrap in één kaart met *x van 8 ingevuld*, doelpuntenmakers met *Andere speler…* en *scoort niet in jouw uitslag*, *Superronde!*, *Deze ronde wordt nu gespeeld*, begonnen wedstrijden met LIVE/RUST/*Afgelopen, uitslag volgt*, de voorspellingen van iedereen als raster (lang drukken: *Vergelijk met mij*), *Alles uitklappen*, tussenstand zelf invullen (als de beheerder live standen op handmatig zet), *Punten deze ronde*, de hele puntentelling, de opslagbalk met dezelfde teksten en het **rondeoverzicht als plaatje** om te delen.
  - **Stand** (`StandScherm.kt`, `data/StandGegevens.kt`): de wissel *Live/Tussenstand – Officieel* in de kop van de kaart, *Als het zo blijft* / *Tussenstand ronde X* met kolom *R9* en pijltjes t.o.v. de officiële stand, officieel *Na ronde N ▾* (eerdere stand terugkijken, *Huidige stand*) met kolommen *R8* en *Extra*, plek 1–3 in goud/zilver/brons, gouden bolletjes voor gewonnen rondes met uitleg, lang drukken: *Vergelijk met mij*, *Punten per ronde* met vaste naamkolom, en *Wat als* precies als de iPhone (Nu/Extra/Totaal, pijltjes, topscorer nu, rondes en punten die nog te halen zijn).
  - **Competitie** (`CompetitieScherm.kt`): *Clubs* / *Topscorers* / *Extra* zoals de iPhone. Clubs: *Stand na ronde N* (of *Thuisstand*/*Uitstand*), rode *Live*-knop (staat standaard aan), LIVE-label en rood streepje bij clubs die spelen, pijltjes t.o.v. de stand zonder live, uitleg over de volgorde. Topscorers: filter *Alle clubs*, *Zoek speler*, top 10 met *Toon meer (n)* / *Toon alleen top 10*, wie hem voorspelde (*jou*), voetregel met aantal, bijgewerkt en bron. Extra: uitleg, spelerkeuze (*Jij* eerst), topscorerkaart met punten *nu*, *Eindstand van jou* met plek nu en punten per regel, en *Als het seizoen nu was afgelopen*.
  - **Vensters**: *Deelnemer* (medailles, naam · lievelingsclub, *Alle rondes* met *Nog bezig* en punten), *voorspellingen van één ronde* precies als de iPhone (datum · tijd, beide clubs, *Voorspeld 2-1 · doelpuntenmakers · soort +bonus*, alleen begonnen wedstrijden, *blijft geheim tot de aftrap*), *Vergelijk* (titel *Ronde N*, puntenbolletjes), *Wedstrijdverslag* (zelfde teksten bij de statistieken, clubs boven de eerste statistiekkaart, *Open bij Eyecons* bij een video), reacties als kleine emoji's achter de naam in Ronde, *Sleep voor details* / *Laatste* bij de grafiek en *Veeg →* bij *Per speler*. Club, speler, nieuws, prijzen, zoeken en geluk waren al gelijk.
  - **Inloggen en koppelen**: drie standen zoals de iPhone (*Inloggen*, *Account aanmaken*, *Wachtwoord vergeten* met *Stuur herstelmail*), *Log in met hetzelfde account als in de webapp.*, *Probeer de app* met uitleg en links naar Privacybeleid en Contact. *Wie ben jij?* vraagt eerst *Ben jij …?* (*Dit kun je daarna niet zelf meer wijzigen.*), met de uitleg over losmaken door de beheerder, *Account verwijderen* en *Ingelogd als …*. Inloggen met Apple en de uitnodigingscode zijn alleen voor de App Store en horen niet in de Android-app.
  - **Widgets**: zelfde koppen en teksten als de iPhone. *VOLGENDE RONDE* met *Ronde N*, *Op slot over …*, *Jij: 6 van 9* of *Alles ingevuld*, en *x van 8 klaar*. *JOUW STAND* / *STAND · LIVE* met plek, punten en *Koploper* of *12 achter …* (met extra punten, zoals Thuis). De live-widget toont eerst een wedstrijd die nu bezig is (Wedstrijd van de Dag eerst), anders de Wedstrijd van de Dag van de ronde; kop *WEDSTRIJD VAN DE DAG* of *LIVE*, status *Rust*/*Afgelopen*/*Uitslag*/*za 14:30*, *Jij: 2–1* met de punten. Breed neergezet staan de clubs naast de stand, net als de middelgrote iPhone-widget. Widgets op het vergrendelscherm en de Live Activity bestaan niet op Android; daarvoor is er de doorlopende melding *Live scorebord*.
  - Alle spelersschermen staan nu gelijk met de iPhone-app.
- **Eenmalige instellingen (allemaal klaar):**
  - Android-app (`nl.tweededivisiepoule.app`) met SHA-1 toegevoegd in Firebase; `firestore.rules` gepubliceerd.
  - Firebase App Distribution aangezet met testgroep `vrienden` (er is nog **geen** versie/mail verstuurd).
  - Ondertekensleutel (`poule-release.jks`) aangemaakt op Windows en alle **8 GitHub-geheimen** staan goed ingesteld (`GOOGLE_SERVICES_JSON`, `POULE_SPELERS`, `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `FIREBASE_APP_ID`, `FIREBASE_SA` met rol *Firebase App Distribution Admin*).

---

## Wat er nu direct kan gebeuren

1. **Fase 3 samenvoegen**, eerst de pull request in `poule-app` (meldingen voor Android), dan die in `poule-android`.
2. **Eerste versie verspreiden: pas als Dirk zegt dat we klaar zijn.** Dan: op GitHub naar **Actions → Naar Firebase App Distribution → Run workflow** en kies groep **`ik`** (om eerst zelf in de Pixel-emulator te testen) of **`vrienden`**.

---

## Wat er nog gebouwd moet worden

### Fase 2 — Verdieping, grafieken & gezelligheid
- Gebouwd (zie hierboven), clublogo's ook.

### Fase 3 — Typisch Android: pushmeldingen, widgets & live-melding
- Gebouwd (zie hierboven), weblinks ook (wacht op de SHA-256-vingerafdruk in de Firebase-console).
