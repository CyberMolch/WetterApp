#!/usr/bin/env python3
"""Rauchtest des minifizierten Release-Builds (R8) im Emulator."""
import os, re, subprocess, time
OUT = "out/release"
PKG = "de.wetterapp.mobile"
os.makedirs(OUT, exist_ok=True)

def sh(cmd, timeout=180):
    print("$", cmd, flush=True)
    r = subprocess.run(cmd, shell=True, capture_output=True, text=True, errors="replace", timeout=timeout)
    if r.stdout.strip(): print(r.stdout.strip()[:1500])
    if r.stderr.strip(): print(r.stderr.strip()[:1500])
    return r.stdout

def tap(text):
    sh("adb shell uiautomator dump /sdcard/ui.xml", timeout=60)
    xml = sh("adb shell cat /sdcard/ui.xml", timeout=60)
    for label in ["Wait", "OK"]:
        m = re.search(r'text="%s"[^>]*package="android"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % label, xml) or \
            re.search(r'package="android"[^>]*text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % label, xml)
        if m:
            x1, y1, x2, y2 = map(int, m.groups()); sh(f"adb shell input tap {(x1+x2)//2} {(y1+y2)//2}"); time.sleep(2)
    m = re.search(r'(?:text|content-desc)="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(text), xml)
    if not m:
        print(f"!! '{text}' nicht gefunden"); return False
    x1, y1, x2, y2 = map(int, m.groups()); sh(f"adb shell input tap {(x1+x2)//2} {(y1+y2)//2}"); return True

sh("adb logcat -c")
sh("adb install -r -g /tmp/release-test-signed.apk", timeout=300)
for p in ["ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "POST_NOTIFICATIONS"]:
    sh(f"adb shell pm grant {PKG} android.permission.{p}")
sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
time.sleep(10)
tap("Standort freigeben")
time.sleep(35)
sh(f"adb exec-out screencap -p > {OUT}/40_release_home.png")
# Koordinaten der Reiter merken (UI-Dump funktioniert nur ohne Daueranimationen)
xml = sh("adb shell uiautomator dump /sdcard/ui.xml && adb shell cat /sdcard/ui.xml", timeout=90)
coords = {}
for t in ["Radar", "Warnungen", "Pollen", "Mehr"]:
    m = re.search(r'(?:text|content-desc)="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % t, xml)
    if m:
        x1, y1, x2, y2 = map(int, m.groups()); coords[t] = ((x1 + x2) // 2, (y1 + y2) // 2)
print("Reiter:", coords)
# Animationen systemweit einschalten und App neu starten → Wettereffekte laufen
for k in ["animator_duration_scale", "transition_animation_scale", "window_animation_scale"]:
    sh(f"adb shell settings put global {k} 1")
sh(f"adb shell am force-stop {PKG}")
sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
time.sleep(1.2); sh(f"adb exec-out screencap -p > {OUT}/46_anim_start_a.png")
time.sleep(0.6); sh(f"adb exec-out screencap -p > {OUT}/46_anim_start_b.png")
time.sleep(12)
sh(f"adb exec-out screencap -p > {OUT}/47_anim_home_a.png")
time.sleep(0.7)
sh(f"adb exec-out screencap -p > {OUT}/47_anim_home_b.png")
for i, t in enumerate(["Radar", "Warnungen", "Pollen", "Mehr"], start=41):
    if t in coords:
        sh(f"adb shell input tap {coords[t][0]} {coords[t][1]}")
        time.sleep(10); sh(f"adb exec-out screencap -p > {OUT}/{i}_release_{t.lower()}.png")
crash = sh("adb logcat -d -b crash", timeout=60)
open(f"{OUT}/crash.txt", "w").write(crash)
open(f"{OUT}/app-log.txt", "w").write(sh("adb logcat -d -v time -s WetterApp:V AndroidRuntime:E", timeout=120)[-100000:])
print("RELEASE: ABSTURZ" if (PKG in crash and "FATAL" in crash) else "RELEASE: KEIN ABSTURZ")
