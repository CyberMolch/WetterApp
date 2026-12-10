# Release-Signatur

Android installiert ein Update nur, wenn **Application-ID** (`de.wetterapp.mobile`) und **Signaturschlüssel** mit der installierten App übereinstimmen. Den Keystore deshalb **dauerhaft aufbewahren** (mindestens zwei Sicherungen, z. B. Passwortmanager und verschlüsselter USB-Stick). Geht er verloren, kann die App nur noch nach Deinstallation (mit Datenverlust) neu installiert werden.

> Das Repository ist öffentlich. Keystore (`*.jks`) und `keystore.properties` dürfen **nie** eingecheckt werden. Die `.gitignore` schließt sie aus.

## Vorhandener Schlüssel (Version 1.0.0)

Version 1.0.0 wurde mit dem Keystore `wetterapp-release.jks` (Alias `wetterapp`, RSA 4096, gültig bis 2059) signiert. Keystore und Passwörter wurden dir separat übergeben.

SHA-256-Fingerabdruck des Zertifikats:
`24:27:0A:08:CA:33:2F:70:17:F6:B0:49:A7:E1:D4:33:18:DC:CB:7B:53:34:F4:F0:B2:42:5E:D0:1B:E1:02:06`

Einrichten im Projekt:

```
WetterApp/
├─ keystore.properties          (nicht im Git)
└─ signing/wetterapp-release.jks (nicht im Git)
```

`keystore.properties`:

```properties
storeFile=signing/wetterapp-release.jks
storePassword=…
keyAlias=wetterapp
keyPassword=…
```

Alternativ gehen auch Umgebungsvariablen: `WETTERAPP_KEYSTORE_FILE`, `WETTERAPP_KEYSTORE_PASSWORD`, `WETTERAPP_KEY_ALIAS`, `WETTERAPP_KEY_PASSWORD`.

## Neuen Keystore erzeugen (nur falls noch keiner existiert)

```bash
scripts/create-keystore.sh          # erzeugt signing/wetterapp-release.jks + keystore.properties
```

oder manuell:

```bash
keytool -genkeypair -keystore signing/wetterapp-release.jks -storetype PKCS12 \
  -alias wetterapp -keyalg RSA -keysize 4096 -validity 12000 \
  -dname "CN=WetterApp, O=CyberMolch, C=DE"
```

## Eine unsignierte APK nachträglich signieren

So wurde 1.0.0 erzeugt: CI baut `app-release-unsigned.apk`, die Signatur erfolgt lokal.

```bash
zipalign -c -p 4 WetterApp-Android-1.0.0-release-unsigned.apk   # Prüfung (von AGP bereits ausgerichtet)
apksigner sign --ks signing/wetterapp-release.jks --ks-key-alias wetterapp \
  --out WetterApp-Android-1.0.0-release.apk WetterApp-Android-1.0.0-release-unsigned.apk
apksigner verify --print-certs WetterApp-Android-1.0.0-release.apk
```

## Signieren in GitHub Actions (optional)

Wer Release-APKs direkt in CI signieren will, legt den Keystore als Base64-**Secret** an (`WETTERAPP_KEYSTORE_BASE64` und die drei Passwörter/Alias). Danach im Workflow vor dem Build entpacken und die Umgebungsvariablen oben setzen. Secrets sind auch in öffentlichen Repos nicht einsehbar.
