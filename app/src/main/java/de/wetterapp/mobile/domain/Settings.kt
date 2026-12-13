package de.wetterapp.mobile.domain

enum class ProviderId(val displayName: String, val shortName: String) {
    AUTO("Automatisch", "Auto"),
    OPEN_METEO("Open-Meteo", "Open-Meteo"),
    BRIGHT_SKY("DWD über Bright Sky", "DWD"),
    MET_NORWAY("MET Norway", "MET Norway"),
    DWD("Deutscher Wetterdienst (DWD)", "DWD"),
    RAINVIEWER("RainViewer", "RainViewer"),
    CAMS("Open-Meteo (CAMS)", "CAMS");

    companion object {
        fun parse(s: String?, default: ProviderId): ProviderId = entries.firstOrNull { it.name == s } ?: default
    }
}

enum class Feature(val label: String) {
    WEATHER("Wetter"), RADAR("Radar"), POLLEN("Pollen"), WARNINGS("Warnungen"), AIR("Luftqualität"), SNOW("Schnee")
}

/** Welche Anbieter je Funktion wählbar sind – nur, was tatsächlich implementiert ist. */
object ProviderOptions {
    val weather = listOf(ProviderId.AUTO, ProviderId.OPEN_METEO, ProviderId.BRIGHT_SKY, ProviderId.MET_NORWAY)
    val radar = listOf(ProviderId.AUTO, ProviderId.DWD, ProviderId.RAINVIEWER)
    val pollen = listOf(ProviderId.AUTO, ProviderId.DWD, ProviderId.CAMS)
    val warnings = listOf(ProviderId.AUTO, ProviderId.BRIGHT_SKY)

    fun description(id: ProviderId, feature: Feature): String = when (id) {
        ProviderId.AUTO -> when (feature) {
            Feature.WEATHER -> "Open-Meteo; bei Ausfall DWD (Bright Sky, nur DE) bzw. MET Norway"
            Feature.RADAR -> "DWD-Radar in Deutschland und Nachbarländern, sonst RainViewer"
            Feature.POLLEN -> "DWD-Pollenflug in Deutschland, sonst CAMS-Modell (Europa)"
            Feature.WARNINGS -> "Amtliche DWD-Warnungen (nur Deutschland)"
            else -> "Beste verfügbare Quelle"
        }
        ProviderId.OPEN_METEO -> "Weltweit, bis 16 Tage, stündlich; nichtkommerzielle Nutzung"
        ProviderId.BRIGHT_SKY -> "DWD-Daten (MOSMIX, Stationen) via brightsky.dev; nur Deutschland, ca. 10 Tage"
        ProviderId.MET_NORWAY -> "Weltweit, ca. 9 Tage; CC BY 4.0"
        ProviderId.DWD -> when (feature) {
            Feature.RADAR -> "Niederschlagsradar (RV-Produkt), 5-minütig, inkl. Kurzfristvorhersage"
            Feature.POLLEN -> "Pollenflug-Gefahrenindex für 27 Regionen in Deutschland"
            else -> "Amtliche Daten des Deutschen Wetterdienstes"
        }
        ProviderId.RAINVIEWER -> "Weltweites Radar-Mosaik, 10-minütig, Schnee farblich getrennt; nur private Nutzung"
        ProviderId.CAMS -> "Copernicus-Modell (Europa), Pollenkonzentration in Pollen/m³"
    }
}

enum class TempUnit(val label: String, val symbol: String) { CELSIUS("Celsius (°C)", "°C"), FAHRENHEIT("Fahrenheit (°F)", "°F") }
enum class WindUnit(val label: String, val symbol: String) { KMH("km/h", "km/h"), MS("m/s", "m/s"), KNOTS("Knoten (kn)", "kn") }
enum class PrecipUnit(val label: String, val symbol: String) { MM("Millimeter (mm)", "mm"), INCH("Zoll (in)", "in") }
enum class SnowUnit(val label: String, val symbol: String) { CM("Zentimeter (cm)", "cm"), INCH("Zoll (in)", "in") }

/** Kacheln der Startseite. Reihenfolge und Sichtbarkeit sind einstellbar. */
enum class DashboardTile(val label: String) {
    HOURLY("Stündliche Vorhersage"),
    RADAR("Wetterradar"),
    SNOW("Schneehöhe & Wintersport"),
    SUN("Sonne & UV"),
    POLLEN("Boden & Pollen"),
    DAILY("7-Tage-Trend"),
    DETAILS("UV & Luftqualität");

    /** Kacheln mit Modus (Automatisch/Immer/Aus) statt einfachem Ein/Aus. */
    val hasMode: Boolean get() = this == SNOW || this == SUN

    companion object {
        /** Reihenfolge des Designs 1.0b: Radar, Stündlich, Boden & Pollen, 7-Tage-Trend, danach Saison-Kacheln. */
        val defaultOrder = listOf(RADAR, HOURLY, POLLEN, DAILY, SNOW, SUN, DETAILS)

        /** Liest gespeicherte Namen; der frühere Kombi-Eintrag RADAR_SNOW wird auf RADAR + SNOW abgebildet. */
        fun parseList(names: List<String>): List<DashboardTile> = names.flatMap { n ->
            if (n == "RADAR_SNOW") listOf(RADAR, SNOW) else listOfNotNull(entries.firstOrNull { it.name == n })
        }.distinct()
    }
}

enum class TileMode(val label: String) {
    AUTO("Automatisch"), ALWAYS("Immer anzeigen"), OFF("Ausblenden");
}

/**
 * Saisonale Logik der Startseite: Schnee erscheint im Modus „Automatisch“ von November bis April
 * oder sobald Schnee liegt bzw. angesagt ist; „Sonne & UV“ erscheint automatisch, wenn Schnee nicht angezeigt wird.
 */
object Seasonal {
    fun isSnowSeason(month: Int): Boolean = month >= 11 || month <= 4

    fun snowRelevant(snow: SnowData?, month: Int = java.time.LocalDate.now().monthValue): Boolean =
        isSnowSeason(month) || (snow?.valleyDepthCm ?: 0.0) >= 0.5 || (snow?.expectedSnow72hCm ?: 0.0) >= 0.5

    fun showSnow(s: AppSettings, snow: SnowData?, month: Int = java.time.LocalDate.now().monthValue): Boolean = when (s.snowMode) {
        TileMode.ALWAYS -> true
        TileMode.OFF -> false
        TileMode.AUTO -> snowRelevant(snow, month)
    }

    fun showSun(s: AppSettings, snow: SnowData?, month: Int = java.time.LocalDate.now().monthValue): Boolean = when (s.sunMode) {
        TileMode.ALWAYS -> true
        TileMode.OFF -> false
        TileMode.AUTO -> !showSnow(s, snow, month)
    }

    /** Sichtbare Kacheln in Nutzerreihenfolge. */
    fun visibleTiles(s: AppSettings, snow: SnowData?, month: Int = java.time.LocalDate.now().monthValue): List<DashboardTile> =
        s.tileOrder.filter { t ->
            when (t) {
                DashboardTile.SNOW -> showSnow(s, snow, month)
                DashboardTile.SUN -> showSun(s, snow, month)
                else -> t in s.tiles
            }
        }
}

enum class MapStyle(val label: String, val url: String) {
    STANDARD("Standard", "https://tiles.openfreemap.org/styles/liberty"),
    DARK("Dunkel", "https://tiles.openfreemap.org/styles/dark"),
    BRIGHT("Hell", "https://tiles.openfreemap.org/styles/bright"),
    POSITRON("Schlicht", "https://tiles.openfreemap.org/styles/positron"),
}

data class AppSettings(
    val weatherProvider: ProviderId = ProviderId.AUTO,
    val radarProvider: ProviderId = ProviderId.AUTO,
    val pollenProvider: ProviderId = ProviderId.AUTO,
    val warningProvider: ProviderId = ProviderId.AUTO,
    val autoFallback: Boolean = true,
    val refreshMinutes: Int = 60,
    val warningNotifications: Boolean = false,
    val warningMinLevel: Int = 2,
    val pollenNotifications: Boolean = false,
    val pollenThreshold: Int = 4,
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val precipUnit: PrecipUnit = PrecipUnit.MM,
    val snowUnit: SnowUnit = SnowUnit.CM,
    val tiles: Set<DashboardTile> = DashboardTile.entries.toSet(),
    val tileOrder: List<DashboardTile> = DashboardTile.defaultOrder,
    val snowMode: TileMode = TileMode.AUTO,
    val sunMode: TileMode = TileMode.AUTO,
    val useDeviceLocation: Boolean = true,
    val mapStyle: MapStyle = MapStyle.STANDARD,
    val selectedPlaceId: String? = null,
    val onboardingDone: Boolean = false,
    val animations: Boolean = true,
)
