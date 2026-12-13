# Changelog

## 1.0d (versionCode 9) – 2026-12-13

- Warnung oben dezenter: eine schmale Zeile im Stil der Status-Kapseln („⚠ Glätte · Stufe 1 · bis morgen 10:00“), Farbe nur am Symbol und an der Stufe, kein Pulsieren, keine Farbleiste; Details weiterhin per Tippen

## 1.0c (versionCode 8) – 2026-12-13

- Warnbereich oben neu gestaltet: dunkle Karte statt greller Rahmen mit Leuchten, Farbleiste und Symbol in Warnstufenfarbe, Ereignis in normaler Schreibweise („Glätte & Schneefall“ statt Großbuchstaben), Stufenanzeige mit 4 Segmenten und DWD-Bezeichnung, Gültigkeit in eigener Zeile; weitere Warnungen als „+N“; ab Stufe 3 pulsiert das Symbol
- Statuszeile als zwei ruhige Kapseln: Aktualisierung (grüner bzw. gelber Punkt) und Quelle (antippen zum Wechseln)

## 1.0b (versionCode 7) – 2026-12-13

Neues Design nach Entwurf (alle bisherigen Funktionen bleiben erhalten):

- „Aktuelles Wetter“ mit animiertem, wetterabhängigem Hintergrund: Himmel nach Wetter und Tageszeit, Sonne/Mond mit Leuchten, Sterne, ziehende Wolken, fallender Schnee/Regen/Hagel, Nebelschwaden, Windschlieren, Blitze; Landschaft nach Höhe (Flachland mit Baumreihe, Hügelland, Berge) mit Schneedecke, wenn Schnee liegt
- Kopfzeile mit App-Logo, Ort mit Postleitzahl, Landkreis und Gelände/Höhe („Flachland (75 m ü. NN)“)
- Amtliche Warnung als Banner mit DWD-Warnstufe („Stufe 2 von 4“), Gültigkeit und Kurztext
- Infoleiste: Wind mit Böen, Luftfeuchte mit Niederschlagsmenge, Schneehöhe (bzw. UV-Index ohne Schnee), Bodentemperatur
- Live-Wetterradar als Kachel: dunkle Karte mit Ortsnamen, LIVE-Kennzeichen, Radar-Typ wählbar (DWD / RainViewer mit Schnee), Maßstab, Zeitleiste der letzten 2 Stunden mit Play/Pause, Farblegende
- Stündliche Vorhersage: Temperaturkurve mit Farbverlauf, Niederschlag in 15-Minuten-Balken, Windrichtung und -stärke, „Beste Trockenzeit“
- Neue Kachel „Boden & Pollen“: Bodentemperatur/Bodenfrost, geschätzte Frosttiefe und Bodenfeuchte (Modellwerte, gekennzeichnet) neben der Pollenbelastung
- 7-Tage-Trend mit Gelände im Titel
- Untere Leiste: Wetter · Radar · Warnungen · Pollen · Mehr; „Schnee & Wintersport“ über die Startseiten-Kachel (saisonal automatisch) und unter „Mehr“
- Reihenfolge der Startseiten-Kacheln einmalig auf die neue Standardreihenfolge gesetzt (Sichtbarkeit und Modi bleiben)
- Neue kostenlose Datenfelder (Open-Meteo, ohne Schlüssel): Bodentemperatur 0/6/18/54 cm, Bodenfeuchte, 15-Minuten-Niederschlag; Landkreis aus der Ortssuche
- Datenbank-Migration 1 → 2 (Landkreis bei Favoriten), Favoriten bleiben erhalten

## 1.0a (versionCode 6) – 2026-12-11

- Versionsbezeichnung neu begonnen: Nachfolger von 1.2.1. Der interne versionCode zählt weiter (6), damit die App weiterhin als Update über ältere Versionen installiert werden kann.
- Behoben: Beim Scrollen lief der Inhalt seitlich, unterhalb (Gestenbereich) und leicht durchscheinend durch die untere Navigationsleiste. Die Leiste hat jetzt einen deckenden Unterbau mit weicher Ausblendkante; Listen enden mit genug Abstand darüber.

## 1.2.1 (versionCode 5) – 2026-12-11

- Behoben: Radar-Vorschau auf der Startseite blieb auf manchen Geräten bei „Radar wird geladen …“ hängen – jetzt eine echte, nicht-interaktive Live-Karte (animiert, letzte Stunde)
- Behoben: „+0 cm“ bei der Schneeprognose; ein Plus erscheint nur noch bei tatsächlichem Neuschnee
- Skigebiet wird jetzt manuell gewählt (Suche nach Name über OpenStreetMap, optional Umkreissuche mit Zeitlimit) und als „Berg“-Wert auf der Startseite verwendet
- Keine automatische Skigebiets- und Gipfelsuche mehr im Flachland; die Schneekachel lädt höchstens 10 Sekunden auf Gipfeldaten

## 1.2.0 (versionCode 4) – 2026-12-11

- Übersichtlichere Startseite: stündliche Vorhersage deutlich größer (5 Stunden pro Bildschirmbreite, wischbar) mit Niederschlagsbalken
- Wetterradar als eigene Kachel in voller Breite mit animierter Vorschau der letzten Stunde
- Schneehöhe als eigene Kachel in voller Breite: Tal und Berg groß, Neuschnee 24 h, Prognose 72 h, Nullgradgrenze, 10-Tage-Verlauf
- Neue Kachel „Sonne & UV“ (UV-Index mit Einstufung, Sonnenauf-/-untergang, Sonnenstunden)
- Startseite anpassbar: jede Kachel ein-/ausblendbar und in der Reihenfolge änderbar
- Schnee-Kachel mit Modus Automatisch (Nov.–Apr. oder bei Schnee), Immer oder Aus; im Sommer erscheint automatisch „Sonne & UV“
- Ist Schnee ausgeblendet, ersetzt „Vorhersage“ den Reiter „Schnee“ in der Navigationsleiste

## 1.1.1 (versionCode 3) – 2026-12-10

- Inhalte scrollen nicht mehr sichtbar unter der Statusleiste durch: Der Bereich der Statusleiste behält den App-Hintergrund, mit weichem Übergang darunter

## 1.1.0 (versionCode 2) – 2026-12-10

- Temperaturen werden auf ganze Grad gerundet angezeigt (z. B. „4°C“ statt „3.7°C“; ±0,5 wird vom Nullpunkt weg gerundet)
- Animationen und Wettereffekte: fallender Schnee und Regen, schwebende Wolken, sanft glühende Sonne, Blitze bei Gewitter, ziehender Nebel
- Stündliche Temperaturkurve zeichnet sich ein, Temperaturbalken der Mehrtagesvorhersage wachsen, Pollenmarker gleitet an seine Position
- Karten der Startseite blenden zeitversetzt ein, Temperaturwechsel wird animiert, pulsierender „Live“-Punkt
- Weiche Seitenübergänge und animierte Navigationsleiste
- Neue Einstellung „Animationen & Wettereffekte“ (folgt zusätzlich der Android-Einstellung „Animationen entfernen“)

## 1.0.0 (versionCode 1) – 2026-12-10

Erste Version.

- Startseite pixelnah nach Designvorlage (Design-Tokens in `ui/theme/Theme.kt`), native Wettergrafiken
- Aktuelles Wetter, stündliche Vorhersage mit Temperaturkurve, 7-Tage-Liste mit Temperaturbalken
- Detailvorhersage 24 h / 48 h / 7 / 10 / 14 Tage (je nach Anbieter) mit Diagrammen und Tagesdetails
- Interaktives Radar (MapLibre): DWD-Niederschlagsradar inkl. Kurzfristvorhersage, RainViewer weltweit mit Schnee
- Schnee & Wintersport (Modellwerte, Gipfel aus OSM, Skigebietssuche)
- Pollenflug (DWD-Index bzw. CAMS-Modell), app-eigener Index 0–10 dokumentiert
- Luftqualität (EAQI + Schadstoffe), Sonne & Mond (lokale Berechnung)
- Amtliche DWD-Warnungen mit Benachrichtigung (WorkManager)
- Ortssuche weltweit inkl. PLZ, GPS optional, Favoriten mit Reihenfolge
- Modulare Anbieterarchitektur mit automatischem Wechsel, Offline-Cache, Markierung veralteter Daten
- Einstellungen: Anbieter, Einheiten, Intervall, Benachrichtigungen, Kacheln, Kartenstil, Datenschutz, Lizenzen
- In-App-Update-Prüfung über den öffentlichen Branch `updates`
