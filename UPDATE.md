# Updates veröffentlichen

## Regeln (nie ändern)

- `applicationId = "de.wetterapp.mobile"` bleibt immer gleich.
- Immer mit **demselben Keystore** signieren (siehe SIGNING.md).
- Den `versionCode` bei jeder Version **erhöhen** (1 → 2 → 3 …) und `versionName` anpassen (z. B. 1.0.1).
- Datenbank-Änderungen (Room, `AppDatabase`) nur mit `version` + 1 und einer **Migration** (`addMigrations`). Niemals destruktiv, sonst gehen Favoriten verloren. Das Schema wird nach `app/schemas/` exportiert.
- DataStore-Schlüssel nicht umbenennen; neue Einstellungen brauchen Standardwerte.

## Ablauf

1. In `app/build.gradle.kts` `appVersionName` und `appVersionCode` anpassen, Changelog in `CHANGELOG.md` und `ui/more/InfoScreen.kt` ergänzen.
2. Signierte APK bauen: `./gradlew exportReleaseApk`
3. Prüfsumme bilden: `sha256sum dist/WetterApp-Android-X.Y.Z-release.apk`
4. Branch `updates` aktualisieren: APK hineinlegen und `update.json` anpassen:

```json
{
  "versionCode": 2,
  "versionName": "1.0.1",
  "apkUrl": "https://github.com/CyberMolch/WetterApp/raw/updates/WetterApp-Android-1.0.1-release.apk",
  "sha256": "<sha256 der APK>",
  "minSdk": 29,
  "publishedAt": "2027-01-15",
  "changelog": ["Beispiel: Fehlerbehebung Radar"]
}
```

```bash
git checkout updates
cp dist/WetterApp-Android-1.0.1-release.apk .
# update.json bearbeiten
git add -A && git commit -m "Release 1.0.1" && git push
```

5. In der App unter Einstellungen → App-Aktualisierung → „Nach Updates suchen“ prüfen. Die App lädt die APK, prüft SHA-256 und öffnet den Android-Installer. Nutzer müssen beim ersten Mal „Installation aus dieser Quelle zulassen“ bestätigen, so verlangt es Android.

Die Update-Adresse steht in `BuildConfig.UPDATE_URL` und lässt sich mit `-Pwetterapp.updateUrl=…` ändern. Standard: `https://raw.githubusercontent.com/CyberMolch/WetterApp/updates/update.json`.

## Manuelles Update

Die neue APK lässt sich einfach über die bestehende Installation installieren (Dateimanager oder `adb install -r`). Daten bleiben erhalten, solange Signatur und Application-ID gleich sind.
