package de.wetterapp.mobile.ui.more

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.wetterapp.mobile.BuildConfig
import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.InfoRow
import de.wetterapp.mobile.ui.components.ScreenCard
import de.wetterapp.mobile.ui.components.SubScreen
import de.wetterapp.mobile.ui.theme.WType

enum class InfoPage(val title: String) { ABOUT("Über die App"), PRIVACY("Datenschutz"), LICENSES("Lizenzen und Quellen"), CHANGELOG("Changelog") }

private data class Block(val heading: String, val text: String)

@Composable
fun InfoScreen(@Suppress("UNUSED_PARAMETER") vm: MainViewModel, page: InfoPage, onBack: () -> Unit) {
    SubScreen(page.title, onBack, bottomPadding = 24.dp) {
        if (page == InfoPage.ABOUT) {
            item {
                ScreenCard {
                    Text("WetterApp", style = WType.Title)
                    InfoRow("Version", BuildConfig.VERSION_NAME)
                    InfoRow("Versionscode", BuildConfig.VERSION_CODE.toString())
                    InfoRow("Application-ID", BuildConfig.APPLICATION_ID)
                    InfoRow("Build", if (BuildConfig.DEBUG) "Debug" else "Release")
                    Spacer(Modifier.height(6.dp))
                    Text("Kennung gegenüber Datenanbietern: ${Http.userAgent}", style = WType.Caption)
                }
            }
        }
        val blocks = when (page) {
            InfoPage.ABOUT -> about
            InfoPage.PRIVACY -> privacy
            InfoPage.LICENSES -> licenses
            InfoPage.CHANGELOG -> changelog
        }
        blocks.forEach { b ->
            item {
                ScreenCard {
                    Text(b.heading, style = WType.RowBold)
                    Spacer(Modifier.height(4.dp))
                    Text(b.text, style = WType.Body)
                }
            }
        }
    }
}

private val about = listOf(
    Block(
        "Was die App macht",
        "Native Android-Wetter-App mit aktuellen Werten, stündlicher und mehrtägiger Vorhersage, Wetterradar, " +
            "Schnee- und Pollendaten, Luftqualität, Sonne & Mond und amtlichen Warnungen. Ausschließlich kostenlose Datenquellen, " +
            "keine Werbung, kein Tracking, keine Registrierung.",
    ),
    Block(
        "Ehrliche Datenlage",
        "Nicht jeder Anbieter liefert alle Werte. Fehlende Daten werden als „Keine Daten verfügbar“ angezeigt und nicht geschätzt. " +
            "Schneehöhen sind Modellwerte. Für Pisten-, Lift- und Loipenstatus gibt es keine freie Quelle.",
    ),
    Block(
        "Updates",
        "Updates werden über den Branch „updates“ des öffentlichen Repositorys github.com/CyberMolch/WetterApp verteilt. " +
            "Application-ID und Signaturschlüssel bleiben gleich, daher bleiben Daten bei Updates erhalten.",
    ),
)

private val privacy = listOf(
    Block(
        "Standort",
        "Der Standort wird nur nach deiner Zustimmung über die Android-Standortdienste ermittelt (genau oder ungefähr). " +
            "Es wird keine Hintergrund-Standortberechtigung verwendet. Die Koordinaten werden auf ca. 10 m gerundet (4 Nachkommastellen) " +
            "ausschließlich an die für die Abfrage nötigen Wetterdienste übertragen. Der Ortsname wird über den Geocoder des Android-Systems ermittelt.",
    ),
    Block(
        "Übertragene Daten",
        "An Open-Meteo, Bright Sky (DWD-Daten), MET Norway, DWD, RainViewer, OpenFreeMap und die Overpass-API (OpenStreetMap) " +
            "werden nur Koordinaten bzw. Kartenausschnitte, technische Verbindungsdaten (IP-Adresse) und eine App-Kennung (User-Agent) gesendet. " +
            "Ortssuchen gehen an die Open-Meteo-Geocoding-API. Für einen manuell gewählten Ort (nicht deinen Gerätestandort) werden " +
            "Landkreis und Postleitzahl einmalig über OpenStreetMap Nominatim ergänzt; die Skigebiet-Suche nutzt ebenfalls Nominatim. " +
            "Alle Verbindungen sind HTTPS-verschlüsselt.",
    ),
    Block(
        "Speicherung",
        "Favoriten, Einstellungen und zwischengespeicherte Wetterdaten liegen nur auf deinem Gerät. Es gibt kein Konto, kein Tracking, " +
            "keine Analyse- oder Werbe-SDKs. Die Android-Cloud-Sicherung ist deaktiviert. Unter Einstellungen kannst du Zwischenspeicher " +
            "und den letzten GPS-Ort löschen; Deinstallation entfernt alle Daten.",
    ),
    Block(
        "Berechtigungen",
        "Internet (Wetterdaten), Standort genau/ungefähr (optional), Benachrichtigungen (optional, für Warnungen/Pollen), " +
            "Installation von Paketen (nur für die vom Nutzer bestätigte In-App-Aktualisierung).",
    ),
)

private val licenses = listOf(
    Block("Open-Meteo", "Wetter-, Schnee-, Luftqualitäts- und Pollendaten sowie Ortssuche. Daten unter CC BY 4.0; kostenlose API nur für nichtkommerzielle Nutzung (max. 10.000 Abrufe/Tag). open-meteo.com"),
    Block("Deutscher Wetterdienst (DWD)", "Radar (WMS maps.dwd.de), Pollenflug-Gefahrenindex (opendata.dwd.de), amtliche Warnungen und Vorhersagen. Geodatenzugangsgesetz/DWD-Nutzungsbedingungen, Quellenvermerk „Deutscher Wetterdienst“."),
    Block("Bright Sky", "Freie JSON-API für DWD-Open-Data (MOSMIX, Stationsdaten, Warnungen), brightsky.dev, Quellcode MIT-Lizenz."),
    Block("MET Norway", "Locationforecast 2.0, Norwegisches Meteorologisches Institut, Daten unter CC BY 4.0 (NLOD). Die Daten werden in Einheiten umgerechnet."),
    Block("RainViewer", "Weltweite Radarkacheln, kostenlos für private und bildungsbezogene Nutzung, „Weather data by RainViewer“."),
    Block("Copernicus CAMS", "Luftqualität und Pollenmodell über Open-Meteo, © Copernicus Atmosphere Monitoring Service."),
    Block("Karten", "OpenFreeMap (Kacheln/Stile), © OpenMapTiles, Kartendaten © OpenStreetMap-Mitwirkende (ODbL). Kartenbibliothek MapLibre Native (BSD-2-Clause)."),
    Block("OpenStreetMap / Overpass / Nominatim", "Skigebiete, Gipfelhöhen, Landkreis und Postleitzahl © OpenStreetMap-Mitwirkende, ODbL 1.0, Abfrage über overpass-api.de und nominatim.openstreetmap.org."),
    Block("GeoNames", "Ortsnamen der Ortssuche (über Open-Meteo), CC BY 4.0."),
    Block("Schrift", "Inter von Rasmus Andersson, SIL Open Font License 1.1."),
    Block("Bibliotheken", "AndroidX/Jetpack Compose, Room, DataStore, WorkManager, Navigation (Apache 2.0); Kotlin & kotlinx (Apache 2.0); Retrofit & OkHttp (Apache 2.0); MapLibre Native (BSD-2-Clause)."),
    Block("Astronomie", "Sonnen- und Mondberechnung nach SunCalc (© Vladimir Agafonkin, BSD-2-Clause)."),
)

private val changelog = listOf(
    Block("1.0d (versionCode 9)", "Warnung oben dezenter: schmale Zeile im Stil der Status-Kapseln, Farbe nur an Symbol und Stufe."),
    Block(
        "1.0c (versionCode 8)",
        "Warnbereich neu gestaltet: ruhige dunkle Karte mit Farbleiste, Symbol im Kreis, Ereignis in normaler Schreibweise, " +
            "Stufenanzeige 1–4 und Gültigkeit; Status (Aktualisierung, Quelle) als zwei kleine Kapseln.",
    ),
    Block(
        "1.0b (versionCode 7)",
        "Neues Design: animierter, wetterabhängiger Hintergrund beim aktuellen Wetter (Himmel, Sonne/Mond, Wolken, Schnee, Regen, " +
            "Nebel, Gewitter, Landschaft nach Höhe), Kopfzeile mit PLZ, Landkreis und Höhe, Warnbanner mit Warnstufe, Infoleiste mit Böen, " +
            "Niederschlag, Schnee und Bodentemperatur, Live-Radar mit Zeitleiste und Maßstab, stündliche Kurve mit 15-Minuten-Niederschlag, " +
            "Wind und „Beste Trockenzeit“, neue Kachel „Boden & Pollen“, 7-Tage-Trend; Leiste Wetter · Radar · Warnungen · Pollen · Mehr.",
    ),
    Block("1.0a (versionCode 6)", "Versionsbezeichnung neu begonnen (vorher 1.2.1). Beim Scrollen läuft der Inhalt nicht mehr neben, unter oder durch die untere Navigationsleiste."),
    Block(
        "1.2.1 (versionCode 5)",
        "Radar-Vorschau als Live-Karte (behebt hängendes Laden), kein „+0 cm“ mehr, Skigebiet manuell per Suche wählbar " +
            "und als Bergwert genutzt, keine endlose Suche im Flachland.",
    ),
    Block(
        "1.2.0 (versionCode 4)",
        "Größere stündliche Vorhersage mit Regenbalken, Radar und Schnee als große Kacheln, neue Kachel „Sonne & UV“, " +
            "Startseite sortier- und ausblendbar, Schnee saisonal automatisch; ohne Schnee erscheint „Vorhersage“ in der Leiste.",
    ),
    Block("1.1.1 (versionCode 3)", "Beim Scrollen läuft der Inhalt nicht mehr unter der Statusleiste durch."),
    Block(
        "1.1.0 (versionCode 2)",
        "Temperaturen in ganzen Grad. Animationen und Wettereffekte (fallender Schnee/Regen, schwebende Wolken, Blitze, Nebel), " +
            "animierte Temperaturkurve und -balken, weiche Übergänge. Abschaltbar unter Einstellungen → Darstellung.",
    ),
    Block(
        "1.0.0 (versionCode 1)",
        "Erste Version: Startseite nach Designvorlage, stündliche/7-14-Tage-Vorhersage mit Diagrammen, interaktives Radar (DWD/RainViewer) " +
            "mit Animation und Zeitleiste, Schnee & Wintersport (Modell), Pollenflug (DWD/CAMS), Luftqualität (EAQI), Sonne & Mond, " +
            "DWD-Warnungen mit Benachrichtigung, Ortssuche/Favoriten, Anbieterwahl mit automatischem Wechsel, Offline-Cache, " +
            "In-App-Update-Prüfung.",
    ),
)
