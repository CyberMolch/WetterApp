#!/usr/bin/env bash
# Erzeugt einen dauerhaften Release-Keystore für die WetterApp (nur einmal ausführen!).
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p signing
if [ -f signing/wetterapp-release.jks ]; then
  echo "signing/wetterapp-release.jks existiert bereits – Abbruch (Schlüssel niemals ersetzen)." >&2
  exit 1
fi
read -r -s -p "Neues Keystore-Passwort (mind. 12 Zeichen): " PW; echo
keytool -genkeypair -keystore signing/wetterapp-release.jks -storetype PKCS12 \
  -alias wetterapp -keyalg RSA -keysize 4096 -validity 12000 \
  -storepass "$PW" -keypass "$PW" -dname "CN=WetterApp, O=CyberMolch, C=DE"
printf "storeFile=signing/wetterapp-release.jks\nstorePassword=%s\nkeyAlias=wetterapp\nkeyPassword=%s\n" "$PW" "$PW" > keystore.properties
chmod 600 keystore.properties signing/wetterapp-release.jks
echo "Fertig. Bitte signing/wetterapp-release.jks und das Passwort sicher sichern (nicht ins Git!)."
