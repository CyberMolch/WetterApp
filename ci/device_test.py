#!/usr/bin/env python3
"""Gerätetest im Emulator: installiert die Debug-APK, setzt einen Standort,
öffnet alle Hauptbereiche und speichert Screenshots, UI-Dumps und Absturzlogs."""
import os, re, subprocess, time, xml.etree.ElementTree as ET

OUT = "out/device"
PKG = "de.wetterapp.mobile.debug"
os.makedirs(OUT, exist_ok=True)

def sh(cmd, check=False, timeout=120):
    print("$", cmd, flush=True)
    r = subprocess.run(cmd, shell=True, capture_output=True, text=True, errors="replace", timeout=timeout)
    if r.stdout.strip(): print(r.stdout.strip()[:2000])
    if r.stderr.strip(): print(r.stderr.strip()[:2000])
    if check and r.returncode != 0: raise SystemExit(r.returncode)
    return r.stdout

def shot(name):
    sh(f"adb exec-out screencap -p > {OUT}/{name}.png")

def dump(name):
    sh("adb shell uiautomator dump /sdcard/ui.xml", timeout=60)
    sh(f"adb pull /sdcard/ui.xml {OUT}/{name}.xml")
    try:
        return ET.parse(f"{OUT}/{name}.xml").getroot()
    except Exception as e:
        print("dump parse error", e); return None

def find(root, text, exact=True):
    if root is None: return None
    for n in root.iter("node"):
        t = (n.get("text") or "") + "|" + (n.get("content-desc") or "")
        hit = any((p == text) if exact else (text in p) for p in t.split("|"))
        if hit:
            m = re.findall(r"\d+", n.get("bounds", ""))
            if len(m) == 4:
                x1, y1, x2, y2 = map(int, m)
                return ((x1 + x2) // 2, (y1 + y2) // 2)
    return None

def dismiss_system_dialogs(root):
    """Schließt ANR-/Systemdialoge des Emulators (z. B. 'Pixel Launcher isn't responding')."""
    if root is None: return root
    for label in ["Wait", "Warten", "OK"]:
        for n in root.iter("node"):
            if n.get("package") == "android" and n.get("text") == label:
                m = re.findall(r"\d+", n.get("bounds", ""))
                if len(m) == 4:
                    x1, y1, x2, y2 = map(int, m)
                    print(f"-- Systemdialog geschlossen ({label})")
                    sh(f"adb shell input tap {(x1+x2)//2} {(y1+y2)//2}")
                    time.sleep(2)
                    return dump("tmp")
    return root

def tap_text(text, exact=True, name=None):
    root = dismiss_system_dialogs(dump("tmp"))
    pos = find(root, text, exact)
    if pos is None:
        print(f"!! '{text}' nicht gefunden"); return False
    sh(f"adb shell input tap {pos[0]} {pos[1]}")
    return True

def crashed():
    log = sh("adb logcat -d -b crash", timeout=60)
    return PKG in log and "FATAL" in log

sh("adb wait-for-device", check=True)
sh("adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
sh("adb shell settings put global window_animation_scale 0")
sh("adb logcat -c")
sh("adb install -r -g apk/WetterApp-debug.apk", check=True, timeout=300)
for p in ["ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "POST_NOTIFICATIONS"]:
    sh(f"adb shell pm grant {PKG} android.permission.{p}")
# Standort: Garmisch-Partenkirchen
sh("adb emu geo fix 11.0953 47.4917 708")
time.sleep(3)
sh("adb emu geo fix 11.0953 47.4917 708")
sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
time.sleep(8)
shot("00_onboarding")
tap_text("Standort freigeben")
time.sleep(30)
shot("01_start")
dump("01_start")
# Erneut versuchen, falls noch geladen wird
time.sleep(15)
root = dismiss_system_dialogs(dump("tmp"))
shot("02_home")
root = dump("02_home")
sh("adb shell input swipe 540 1900 540 700 600"); time.sleep(3); shot("03_home_scrolled")
sh("adb shell input swipe 540 1900 540 600 600"); time.sleep(3); shot("04_home_bottom")
sh("adb shell input swipe 540 600 540 2000 300"); sh("adb shell input swipe 540 600 540 2000 300"); time.sleep(2)

# Radar-Kachel der Startseite (Live-Karte) nach etwas Ladezeit nochmals
sh("adb shell input swipe 540 1700 540 1000 600"); time.sleep(12); shot("02b_home_radar")
sh("adb shell input swipe 540 600 540 2000 300"); time.sleep(2)

for i, tab in enumerate(["Radar", "Warnungen", "Pollen", "Mehr"], start=5):
    if tap_text(tab):
        time.sleep(14 if tab == "Radar" else 8)
        shot(f"{i:02d}_{tab.lower()}")
        dump(f"{i:02d}_{tab.lower()}")
        if tab == "Pollen":
            sh("adb shell input swipe 540 1900 540 700 600"); time.sleep(2); shot(f"{i:02d}_{tab.lower()}_b")

# Unterseiten aus "Mehr"
for j, item in enumerate(["Schnee & Wintersport", "Luftqualität", "Sonne & Mond", "Einstellungen", "Orte verwalten"], start=10):
    tap_text("Mehr"); time.sleep(3)
    if tap_text(item):
        time.sleep(7); shot(f"{j:02d}_{re.sub('[^a-z]', '', item.lower())}")
        if item.startswith("Schnee"):
            # Skigebiet-Suche (Feld liegt unterhalb des sichtbaren Bereichs)
            sh("adb shell input swipe 540 1900 540 600 600"); time.sleep(2)
            sh("adb shell input swipe 540 1900 540 600 600"); time.sleep(2)
            shot(f"{j:02d}_schnee_b")
            if tap_text("Skigebiet, Ort oder Berg"):
                time.sleep(1); sh("adb shell input text Fichtelberg"); time.sleep(1)
                sh("adb shell input keyevent 66"); time.sleep(12)
                shot(f"{j:02d}_schnee_suche")
                sh("adb shell input keyevent 4"); time.sleep(1)
        sh("adb shell input keyevent 4"); time.sleep(2)

# Vorhersage-Details
tap_text("Wetter"); time.sleep(4)
if tap_text("Details", exact=False):
    time.sleep(6); shot("20_forecast")
    sh("adb shell input swipe 540 1900 540 700 600"); time.sleep(2); shot("21_forecast_b")
    sh("adb shell input keyevent 4"); time.sleep(2)

# Ortssuche: Annaburg (Flachland, wie im Designentwurf) auswählen und Startseite fotografieren
tap_text("Wetter"); time.sleep(3)
if tap_text("Ort suchen"):
    time.sleep(2); sh("adb shell input text Annaburg"); time.sleep(7); shot("22_search")
    if tap_text("Sachsen-Anhalt", exact=False):
        time.sleep(25)
        shot("23_annaburg")
        sh("adb shell input swipe 540 1900 540 900 600"); time.sleep(10); shot("24_annaburg_b")
        sh("adb shell input swipe 540 1900 540 700 600"); time.sleep(3); shot("25_annaburg_c")
        sh("adb shell input swipe 540 600 540 2000 300"); sh("adb shell input swipe 540 600 540 2000 300"); time.sleep(2)
    else:
        sh("adb shell input keyevent 4"); sh("adb shell input keyevent 4"); time.sleep(2)

# Wetterszenen (nur Debug-Build: feste Szene per Intent) für die Sichtprüfung
scenes = [
    ("SNOW_LIGHT", "false", "75", "true"), ("RAIN", "false", "400", "false"), ("CLEAR", "true", "75", "false"),
    ("THUNDERSTORM", "false", "75", "false"), ("FOG", "false", "75", "false"), ("PARTLY_CLOUDY", "false", "1200", "true"),
    ("CLEAR", "false", "75", "false"), ("SNOW_HEAVY", "true", "900", "true"),
]
for k, (cond, night, elev, snow) in enumerate(scenes):
    sh(f"adb shell am start -S -n {PKG}/de.wetterapp.mobile.MainActivity --es demo_condition {cond} --ez demo_night {night} --es demo_elevation {elev} --ez demo_snow {snow}")
    time.sleep(9)
    dismiss_system_dialogs(dump("tmp"))
    shot(f"40_scene_{k}_{cond.lower()}{'_night' if night == 'true' else ''}")
sh(f"adb shell am start -S -n {PKG}/de.wetterapp.mobile.MainActivity"); time.sleep(6)

# Offline-Test: Netzwerk aus, App neu starten
sh("adb shell svc wifi disable"); sh("adb shell svc data disable")
sh(f"adb shell am force-stop {PKG}"); time.sleep(2)
sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(12)
shot("30_offline")
sh("adb shell svc wifi enable"); sh("adb shell svc data enable")

# Update-Test: dieselbe APK erneut installieren (Daten müssen erhalten bleiben)
sh("adb install -r apk/WetterApp-debug.apk", timeout=300)
sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(15)
shot("31_after_update")

open(f"{OUT}/logcat.txt", "w").write(sh("adb logcat -d -v time", timeout=120)[-400000:])
open(f"{OUT}/mbgl-log.txt", "w").write(sh("adb logcat -d -v time -s Mbgl:V", timeout=120)[-200000:])
open(f"{OUT}/app-log.txt", "w").write(sh("adb logcat -d -v time -s WetterApp:V Mbgl:W AndroidRuntime:E", timeout=120)[-200000:])
open(f"{OUT}/crash.txt", "w").write(sh("adb logcat -d -b crash", timeout=60))
print("CRASH" if crashed() else "KEIN ABSTURZ")
