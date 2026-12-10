#!/usr/bin/env bash
# Veröffentlicht eine signierte Release-APK im öffentlichen Update-Kanal (Branch "updates").
# Aufruf: scripts/publish-update.sh dist/WetterApp-Android-1.0.1-release.apk 2 1.0.1 "Änderung 1" "Änderung 2"
set -euo pipefail
APK="$1"; CODE="$2"; NAME="$3"; shift 3
REPO_URL="$(git config --get remote.origin.url)"
SHA=$(sha256sum "$APK" | cut -d' ' -f1)
FILE="WetterApp-Android-$NAME-release.apk"
TMP=$(mktemp -d)
cp "$APK" "$TMP/$FILE"
CHANGES=$(printf '%s\n' "$@" | python3 -c 'import json,sys; print(json.dumps([l.strip() for l in sys.stdin if l.strip()], ensure_ascii=False))')
cat > "$TMP/update.json" <<JSON
{
  "versionCode": $CODE,
  "versionName": "$NAME",
  "apkUrl": "https://raw.githubusercontent.com/CyberMolch/WetterApp/updates/$FILE",
  "sha256": "$SHA",
  "minSdk": 29,
  "publishedAt": "$(date +%F)",
  "changelog": $CHANGES
}
JSON
cat > "$TMP/README.md" <<MD
# WetterApp – Update-Kanal

Aktuelle Version: **$NAME** (versionCode $CODE)

- APK: [$FILE]($FILE)
- SHA-256: \`$SHA\`

Die App prüft \`update.json\` in diesem Branch. Installation über eine bestehende WetterApp behält alle Daten.
MD
cd "$TMP"
git init -q -b updates
git add -A
git -c user.name="WetterApp Release" -c user.email="release@localhost" commit -qm "Release $NAME"
git push -f "$REPO_URL" updates
echo "Veröffentlicht: $NAME ($SHA)"
