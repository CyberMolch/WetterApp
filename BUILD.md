# Build-Anleitung

## Voraussetzungen

- JDK 17 (z. B. Temurin), Android SDK mit Platform 36 und Build-Tools 35+
- Android Studio (Narwhal oder neuer) **oder** nur die Kommandozeile
- Internetzugang beim ersten Build (Gradle lädt die Bibliotheken)

Der Gradle Wrapper (Gradle 8.14.3) ist enthalten. Die wichtigsten Versionen sind AGP 8.13.2, Kotlin 2.2.21, Compose BOM 2025.12.00 und MapLibre 13.5.0 (siehe `gradle/libs.versions.toml`).

## Debug-APK

```bash
./gradlew assembleDebug
# Ergebnis: app/build/outputs/apk/debug/app-debug.apk
./gradlew exportDebugApk      # kopiert nach dist/WetterApp-Android-1.0.0-debug.apk
```

## Signierte Release-APK

1. Keystore einrichten (siehe [SIGNING.md](SIGNING.md)), `keystore.properties` im Projektwurzelordner anlegen.
2. Bauen:

```bash
./gradlew exportReleaseApk
# Ergebnis: dist/WetterApp-Android-1.0.0-release.apk
```

Optional lässt sich die Kontaktangabe im User-Agent setzen, die MET Norway empfiehlt:
`./gradlew exportReleaseApk -Pwetterapp.contact=mailto:du@example.org`

## Tests

```bash
./gradlew testDebugUnitTest     # Unit-Tests (Domain, Parser, Astronomie, Einheiten)
```

## GitHub Actions

`.github/workflows/android.yml` läuft bei jedem Push:

1. baut die Debug-APK und die unsignierte Release-APK und führt die Unit-Tests aus,
2. startet einen Android-14-Emulator (Pixel 6) und führt `ci/device_test.py` aus: Installation, Standort Garmisch, alle Tabs, Unterseiten, Ortssuche, Offline-Start, Neuinstallation über die bestehende App, jeweils mit Screenshots und Absturzprüfung,
3. lädt alles als Artefakt hoch und schreibt es zusätzlich in den Branch `ci-results`.

Mit `[build-only]` in der Commit-Nachricht wird der Emulatortest übersprungen.
