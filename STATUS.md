# Status 1.1.0: Umsetzung, Tests, Einschränkungen

Stand: 10.12.2026. Gebaut und getestet über GitHub Actions (Ubuntu, JDK 17, Android-SDK 36), Gerätetest im Emulator Android 14 (Pixel 6, 1080 × 2400) mit Standort Garmisch-Partenkirchen und echten Live-Daten.

## Automatisch geprüft

| Prüfung | Ergebnis |
|---|---|
| Build Debug + Release (R8/Minify) | erfolgreich |
| Unit-Tests (11: Wettercodes, Pollenindex, DWD-JSON, WMS-Zeitachse, Astronomie, Einheiten, Windchill) | alle bestanden |
| Installation der APK | erfolgreich |
| Start, Onboarding, Standortfreigabe, GPS-Ortsname | funktioniert (Garmisch-Partenkirchen, Bayern) |
| Echte Wetterdaten (Open-Meteo), Warnungen (DWD), Pollen (DWD), Luftqualität (CAMS), Schnee (Modell) | geladen |
| Alle Tabs (Wetter, Radar, Schnee, Pollen, Mehr) und Unterseiten (Warnungen, Luftqualität, Sonne & Mond, Einstellungen, Orte, Vorhersage) | geöffnet, Screenshots geprüft |
| Ortssuche („Hamburg“) | Treffer inkl. PLZ |
| Radar (DWD) mit Zeitleiste, Vorhersage-Frames, Standortmarker; Radarvorschau auf der Startseite | funktioniert |
| Offline-Start (WLAN/Daten aus) | gespeicherte Daten + Hinweis „Offline • Stand: vor X Min.“ |
| Neuinstallation über die bestehende App (`adb install -r`) | Daten bleiben erhalten |
| **Update 1.0.0 → 1.1.0** (alte Version installiert und benutzt, neue darüber installiert) | Ort, Einstellungen und Freigaben erhalten, kein erneutes Onboarding |
| Animationen (Release-Build, Systemanimationen an): schwebende Wolke, fallender Regen/Schnee, Kurve, Balken | laufen, kein Absturz |
| Ganze Grad (z. B. 6,0 → „6°C“) | geprüft (Unit-Test + Screenshot) |
| Abstürze (Crash-Log) | keine |
| R8-minifizierter Release-Build im Emulator (Start, Radar, Schnee, Pollen, Mehr, Einstellungen) | läuft, kein Absturz |
| Signatur der Release-APK (`apksigner verify`) | gültig (APK Signature Scheme v3), Zertifikat siehe SIGNING.md |
| Update-Kanal (`update.json` + APK im Branch `updates`, raw.githubusercontent.com) | erreichbar, SHA-256 stimmt |

## Nur teilweise oder nicht automatisch geprüft

- **Echtes Gerät:** Getestet wurde nur im Emulator. Kamera, Sensoren und Energiesparmodi realer Geräte sind nicht geprüft.
- **Hintergrund-Benachrichtigungen:** Implementiert mit WorkManager (≥ 15 Min.), aber nicht über längere Zeit im Emulator beobachtet. Eine Zustellung in Echtzeit ist technisch nicht garantiert.
- **In-App-Update:** 1.1.0 liegt im Update-Kanal; eine installierte 1.0.0 bietet das Update unter Einstellungen → App-Aktualisierung an. Der Weg „Download → Android-Installer“ wurde im Emulator nicht automatisiert durchgeklickt (System-Dialog), das Überinstallieren selbst ist getestet.
- **Skigebietssuche/Gipfel (Overpass):** Hängt von öffentlichen Overpass-Servern ab. Während der Tests (10.12.2026) war overpass-api.de überlastet (HTTP 502/Timeout), und overpass.kumi.systems meldete einen eigenen Datenbankfehler. Die App weicht automatisch auf drei Server aus und zeigt sonst „Keine Daten verfügbar“ bzw. „nicht erreichbar“. Die Anzeige des Bergwerts und die Skigebietsliste konnten deshalb im Test **nicht** mit echten Daten bestätigt werden.
- **Andere Displaygrößen:** Das Layout ist adaptiv (Auto-Textgrößen, relative Breiten), geprüft wurde aber nur 1080 × 2400.

## Bewusste Einschränkungen (fehlende kostenlose Datenquellen)

| Funktion | Stand |
|---|---|
| Pistenstatus, geöffnete Lifte, Loipenstatus, Schneequalität | **keine freie Quelle**, Anzeige „Keine Daten verfügbar“ |
| Gemessene Schneehöhe | nicht integriert; angezeigt werden **Modellwerte** (klar gekennzeichnet) |
| Schneefallgrenze | Schätzung Nullgradgrenze − 300 m (gekennzeichnet) |
| Amtliche Warnungen außerhalb Deutschlands | nicht integriert (nur DWD) |
| Pollen außerhalb Deutschlands | CAMS-Modell (Europa, saisonal), ohne Hasel/Esche/Roggen; Einstufung app-eigen |
| UV-Index bei „DWD über Bright Sky“ | nicht geliefert, wird ausgeblendet |
| 14-Tage-Vorhersage | nur Open-Meteo (Bright Sky ca. 10 Tage, MET Norway ca. 9 Tage) |
| Unterscheidung der Niederschlagsart im Radar | nur RainViewer (Schnee separat); DWD-RV-Produkt ohne Phaseninfo |
| Nutzungsbedingungen | Open-Meteo-API nur nichtkommerziell; RainViewer nur private Nutzung |

## Abweichungen von der Vorlage (bewusst, minimal)

- Bei aktiven amtlichen Warnungen erscheint unter der Kopfzeile ein schmaler Hinweisbalken.
- Im Pistenstatus-Feld der Schneekarte steht „Lifte: Keine Daten verfügbar“ statt „Skigebiet: Offen • 14 Lifte“, weil es dafür keine freie Quelle gibt.
- Schriftart: Inter (frei lizenziert) als Ersatz für die in der Vorlage verwendete Systemschrift.
