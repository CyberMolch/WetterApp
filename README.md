# WetterApp – native Android-Wetter-App

Native Android-App (Kotlin, Jetpack Compose) nach verbindlicher UI/UX-Vorlage. Sie nutzt ausschließlich kostenlose Datenquellen und enthält weder Werbung noch Tracking.

| | |
|---|---|
| App-Name | WetterApp |
| Application-ID | `de.wetterapp.mobile` (Debug: `de.wetterapp.mobile.debug`) |
| Version | 1.0.0 (versionCode 1) |
| Android | ab Android 10 (API 29), Target/Compile SDK 36 |
| Sprache | Deutsch |

## Funktionen

- **Startseite nach Vorlage:** Ort und Region, Aktualisierungszeit, aktiver Anbieter (umschaltbar), aktuelle Temperatur, Zustand, Höchst- und Tiefstwert, gefühlte Temperatur, Niederschlagswahrscheinlichkeit, stündliche Vorhersage mit Temperaturkurve, Radarvorschau, Schneehöhe Tal/Berg, Pollenskala grün→rot, 7-Tage-Liste mit Temperaturbalken sowie Wind, Luftfeuchte, UV-Index und Luftqualität.
- **Vorhersage:** 24 h und 48 h stündlich, 7, 10 und 14 Tage (nur angezeigt, wenn der Anbieter sie liefert). Diagramme zu Temperatur, gefühlter Temperatur, Niederschlag und Wahrscheinlichkeit, Schneefall, Wind und Böen, Bewölkung, Feuchte, Luftdruck und UV. Jeder Tag lässt sich einzeln öffnen.
- **Interaktives Radar (MapLibre):** DWD-Niederschlagsradar (5-minütig, mit Kurzfristvorhersage) oder weltweit RainViewer (Schnee farblich getrennt). Dazu Animation, Zeitleiste, Zoom, Verschieben, Vollbild, Standortmarker, Zentrieren, Legende, Zeitstempel und drei Kartenstile.
- **Schnee & Wintersport:** modellierte Schneehöhe im Tal und am höchsten Gipfel im Umkreis (OSM), Neuschnee 24 h, Prognose 24 h/72 h, Nullgradgrenze, geschätzte Schneefallgrenze, Verlauf über 14 Tage und Skigebietssuche (OSM). Für Pisten, Lifte, Loipen und Schneequalität steht ehrlich „Keine Daten verfügbar“.
- **Pollen:** DWD-Pollenflug-Gefahrenindex (8 Arten, 3 Tage) bzw. CAMS-Modell außerhalb Deutschlands. Der app-eigene Index 0–10 ist dokumentiert. Optional mit Benachrichtigung.
- **Luftqualität:** Europäischer AQI, PM2.5, PM10, NO₂, O₃, SO₂, CO und Staub, Verlauf der letzten 24 h und Vorhersage.
- **Sonne & Mond:** Auf- und Untergang, Tageslänge, Sonnenstunden, UV, Mondauf- und -untergang, Mondphase und Beleuchtung (lokal berechnet).
- **Amtliche Warnungen (DWD):** Warnstufe, Gültigkeit, Region, Quelle, vollständiger Text und Handlungsempfehlung. Benachrichtigungen kommen per WorkManager, also nicht in Echtzeit.
- **Orte:** GPS (genau oder ungefähr, optional), weltweite Suche inkl. PLZ, Favoriten mit Reihenfolge, zuletzt gewählter Ort.
- **Einstellungen:** Anbieter je Funktion, automatischer Anbieterwechsel, Intervall, Benachrichtigungen, Einheiten (°C/°F, km/h, m/s, kn, mm/in, cm/in), Dashboard-Kacheln, Kartenstil, Datenschutz, Lizenzen, Version, Changelog und Update-Prüfung.
- **Offline:** Room-Cache mit sichtbarem Datenstand. Veraltete Daten (älter als 3 h) werden markiert, dazu gibt es Fehlerkarten mit „Erneut“.

## Datenquellen

| Funktion | Anbieter | Hinweis |
|---|---|---|
| Wetter | Open-Meteo · DWD über Bright Sky (nur DE) · MET Norway | Automatisch: Open-Meteo, bei Ausfall die anderen |
| Radar | DWD WMS `dwd:Niederschlagsradar` · RainViewer | RainViewer: nur private Nutzung |
| Pollen | DWD Pollenflug-Gefahrenindex · CAMS (Open-Meteo) | CAMS nur Europa, saisonal |
| Warnungen | DWD (über Bright Sky `/alerts`) | nur Deutschland |
| Luftqualität | Open-Meteo / Copernicus CAMS | Modellwerte |
| Schnee | Open-Meteo (Modell) + OSM-Gipfelhöhen | keine Messwerte |
| Karten | OpenFreeMap (OSM) über MapLibre | |
| Ortssuche | Open-Meteo Geocoding (GeoNames) | |

Es gibt keine API-Schlüssel, keine Kosten und keine Zahlungsdaten. Die Open-Meteo-API ist nur für **nichtkommerzielle** Nutzung freigegeben.

## Dokumentation

- [BUILD.md](BUILD.md): bauen (lokal und per GitHub Actions)
- [SIGNING.md](SIGNING.md): Release-Signatur und Keystore
- [UPDATE.md](UPDATE.md): neue Version veröffentlichen, In-App-Update
- [CHANGELOG.md](CHANGELOG.md)
- [LICENSES.md](LICENSES.md): Drittlizenzen und Quellen
- [STATUS.md](STATUS.md): was implementiert und getestet ist und wo es Einschränkungen gibt

## Architektur

```
app/src/main/java/de/wetterapp/mobile/
├─ domain/        Modelle, Wetterzustände, Pollen-/AQI-Skalen, Astronomie, Einheiten
├─ data/
│  ├─ provider/   WeatherProvider, RadarProvider, PollenProvider, WarningProvider, … je Anbieter
│  ├─ repo/       ProviderRegistry (Auswahl + Fallback), WeatherRepository (Cache), PlaceRepository
│  ├─ local/      Room (Favoriten, Cache)   prefs/ DataStore   location/ LocationManager
│  └─ update/     In-App-Update-Prüfung
├─ work/          WorkManager-Hintergrundaktualisierung   notify/ Benachrichtigungen
└─ ui/            Compose: theme/ (Design-Tokens), components/, home/, radar/, forecast/, snow/, pollen/, …
```

MVVM mit Kotlin Coroutines und Flow, Retrofit und OkHttp, kotlinx.serialization, Room, DataStore, WorkManager, Navigation Compose und MapLibre Native.
