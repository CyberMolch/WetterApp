#!/usr/bin/env bash
# Signiert eine unsignierte Release-APK (z. B. aus GitHub Actions) mit dem lokalen Keystore.
# Aufruf: scripts/sign-apk.sh <unsigned.apk> [ausgabe.apk]
set -euo pipefail
cd "$(dirname "$0")/.."
IN="$1"; OUT="${2:-dist/WetterApp-Android-1.0.0-release.apk}"
source <(grep -E '^(storePassword|keyAlias)=' keystore.properties | sed 's/^/export /')
mkdir -p "$(dirname "$OUT")"
APKSIGNER="${APKSIGNER:-$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)/apksigner}"
"$APKSIGNER" sign --ks signing/wetterapp-release.jks --ks-key-alias "$keyAlias" \
  --ks-pass "pass:$storePassword" --key-pass "pass:$storePassword" --out "$OUT" "$IN"
"$APKSIGNER" verify --print-certs "$OUT"
sha256sum "$OUT"
