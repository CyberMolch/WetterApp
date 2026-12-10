#!/usr/bin/env python3
"""Update-Test: vorherige Version (HEAD~1) installieren und benutzen, dann die neue Version
darüber installieren und prüfen, dass Einstellungen/Ort erhalten bleiben (kein erneutes Onboarding)."""
import os, re, subprocess, time
OUT = "out/update"
PKG = "de.wetterapp.mobile.debug"
OLD = "apk/baseline-debug.apk"
NEW = "apk/WetterApp-debug.apk"
os.makedirs(OUT, exist_ok=True)

def sh(cmd, timeout=180):
    print("$", cmd, flush=True)
    r = subprocess.run(cmd, shell=True, capture_output=True, text=True, errors="replace", timeout=timeout)
    if r.stdout.strip(): print(r.stdout.strip()[:1500])
    if r.stderr.strip(): print(r.stderr.strip()[:1500])
    return r.stdout

def dump():
    sh("adb shell uiautomator dump /sdcard/ui.xml", timeout=60)
    return sh("adb shell cat /sdcard/ui.xml", timeout=60)

def tap(xml, text):
    for label in ["Wait"]:
        m = re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % label, xml)
        if m:
            x1, y1, x2, y2 = map(int, m.groups()); sh(f"adb shell input tap {(x1+x2)//2} {(y1+y2)//2}"); time.sleep(2); xml = dump()
    m = re.search(r'(?:text|content-desc)="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(text), xml)
    if not m: print(f"!! '{text}' nicht gefunden"); return False
    x1, y1, x2, y2 = map(int, m.groups()); sh(f"adb shell input tap {(x1+x2)//2} {(y1+y2)//2}"); return True

if not os.path.exists(OLD):
    print("UPDATE-TEST übersprungen (keine Basisversion)"); raise SystemExit(0)
sh("adb wait-for-device")
sh(f"adb uninstall {PKG}")
sh(f"adb install -g {OLD}", timeout=300)
print("Alt:", sh(f"adb shell dumpsys package {PKG} | grep -E 'versionName|versionCode' | head -2"))
for p in ["ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "POST_NOTIFICATIONS"]:
    sh(f"adb shell pm grant {PKG} android.permission.{p}")
sh("adb emu geo fix 11.0953 47.4917 708")
sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
time.sleep(10)
tap(dump(), "Standort freigeben")
time.sleep(30)
sh(f"adb exec-out screencap -p > {OUT}/50_alte_version.png")
sh(f"adb install -r -g {NEW}", timeout=300)
print("Neu:", sh(f"adb shell dumpsys package {PKG} | grep -E 'versionName|versionCode' | head -2"))
sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
time.sleep(20)
sh(f"adb exec-out screencap -p > {OUT}/51_nach_update.png")
xml = dump()
open(f"{OUT}/51_nach_update.xml", "w").write(xml)
onboarding = "Standort freigeben" in xml
place = "Garmisch" in xml
print("UPDATE-TEST:", "OK – Daten erhalten" if (not onboarding and place) else f"PRÜFEN (Onboarding={onboarding}, Ort={place})")
