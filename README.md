# Tweede Divisie Poule — Android-app

Native Android-app in **Kotlin + Jetpack Compose + Material You (Material 3 Expressive)** voor de Tweede Divisie Poule.

## Privacy
Deze repository is openbaar zodat GitHub Actions-bouwtaken gratis op Linux kunnen draaien.
Er staan **geen** echte spelersnamen, e-mailadressen, clublogo's, Firebase-configuraties of ondertekensleutels in deze repository. Die worden pas tijdens de handmatige verspreidingstaak uit GitHub Secrets toegevoegd en direct naar Firebase App Distribution verstuurd.

## Lokaal controleren en bouwen
Vereist Java 21 en Android SDK 36.

```bash
python3 tools/check_material.py --strict
./gradlew testDebugUnitTest recordRoborazziDebug
./gradlew assembleDebug
```
