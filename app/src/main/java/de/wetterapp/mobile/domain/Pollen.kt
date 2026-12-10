package de.wetterapp.mobile.domain

import kotlinx.serialization.Serializable

@Serializable
enum class PollenType(val label: String, val dwdKey: String, val openMeteoKey: String?, val seasonInfo: String) {
    HASEL("Hasel", "Hasel", null, "Hauptblüte meist Januar bis März, bei milder Witterung schon ab Dezember."),
    ERLE("Erle", "Erle", "alder_pollen", "Hauptblüte meist Februar bis April."),
    ESCHE("Esche", "Esche", null, "Hauptblüte meist März bis Mai."),
    BIRKE("Birke", "Birke", "birch_pollen", "Hauptblüte meist April bis Mai, starkes Allergen."),
    GRAESER("Gräser", "Graeser", "grass_pollen", "Hauptblüte meist Mai bis Juli, Ausläufer bis September."),
    ROGGEN("Roggen", "Roggen", null, "Hauptblüte meist Mai bis Juni."),
    BEIFUSS("Beifuß", "Beifuss", "mugwort_pollen", "Hauptblüte meist Juli bis September."),
    AMBROSIA("Ambrosia", "Ambrosia", "ragweed_pollen", "Hauptblüte meist August bis Oktober, stark allergen.");
}

/**
 * Belastungsstufen des DWD-Pollenflug-Gefahrenindex (0 bis 3 in halben Stufen).
 * [appIndex] = DWD-Wert × 10 / 3 → app-eigener Index 0–10 (lineare, dokumentierte Umrechnung).
 */
@Serializable
enum class PollenLevel(val dwdValue: Double, val dwdLabel: String, val label: String) {
    NONE(0.0, "0", "Keine"),
    NONE_LOW(0.5, "0-1", "Keine bis gering"),
    LOW(1.0, "1", "Gering"),
    LOW_MEDIUM(1.5, "1-2", "Gering bis mittel"),
    MEDIUM(2.0, "2", "Mittel"),
    MEDIUM_HIGH(2.5, "2-3", "Mittel bis hoch"),
    HIGH(3.0, "3", "Hoch");

    val appIndex: Double get() = dwdValue * 10.0 / 3.0

    /** Kurzlabel wie im Referenzdesign ("Gering", "Keine", ...). */
    val shortLabel: String
        get() = when (this) {
            NONE -> "Keine"
            NONE_LOW -> "Sehr gering"
            LOW -> "Gering"
            LOW_MEDIUM -> "Gering–mittel"
            MEDIUM -> "Mittel"
            MEDIUM_HIGH -> "Mittel–hoch"
            HIGH -> "Hoch"
        }

    companion object {
        fun fromDwd(raw: String?): PollenLevel? = entries.firstOrNull { it.dwdLabel == raw?.trim() }

        fun fromAppIndex(index: Double): PollenLevel = entries.minBy { kotlin.math.abs(it.appIndex - index) }
    }
}

@Serializable
data class PollenEntry(
    val type: PollenType,
    val level: PollenLevel? = null,
    /** Konzentration in Pollen/m³ (nur Open-Meteo/CAMS). */
    val concentration: Double? = null,
    val available: Boolean = true,
)

@Serializable
data class PollenDay(val date: String, val label: String, val entries: List<PollenEntry>) {
    val maxLevel: PollenLevel? get() = entries.mapNotNull { it.level }.maxByOrNull { it.dwdValue }
}

@Serializable
enum class PollenScale { DWD_INDEX, CAMS_CONCENTRATION }

@Serializable
data class PollenData(
    val providerName: String,
    val attribution: String,
    val fetchedAt: Long,
    val issuedAt: String? = null,
    val nextUpdate: String? = null,
    val regionName: String? = null,
    val scale: PollenScale,
    val days: List<PollenDay>,
    val supported: Boolean = true,
) {
    val today: PollenDay? get() = days.firstOrNull()
}

/**
 * App-eigene Einstufung von CAMS-Pollenkonzentrationen (Pollen/m³) in die DWD-ähnliche Skala.
 * Schwellen orientieren sich an gängigen Einteilungen der Pollenmessnetze (gering/mittel/hoch)
 * und sind ausdrücklich eine Näherung der App, keine amtliche Einstufung.
 */
object PollenConcentrationScale {
    private data class T(val low: Double, val medium: Double, val high: Double)

    private val thresholds = mapOf(
        PollenType.ERLE to T(10.0, 50.0, 100.0),
        PollenType.BIRKE to T(10.0, 50.0, 100.0),
        PollenType.GRAESER to T(5.0, 30.0, 50.0),
        PollenType.BEIFUSS to T(5.0, 15.0, 30.0),
        PollenType.AMBROSIA to T(5.0, 10.0, 20.0),
    )

    fun level(type: PollenType, grainsPerM3: Double?): PollenLevel? {
        if (grainsPerM3 == null) return null
        val t = thresholds[type] ?: return null
        val v = grainsPerM3
        return when {
            v < 1.0 -> PollenLevel.NONE
            v < t.low * 0.5 -> PollenLevel.NONE_LOW
            v < t.low -> PollenLevel.LOW
            v < (t.low + t.medium) / 2 -> PollenLevel.LOW_MEDIUM
            v < t.medium -> PollenLevel.MEDIUM
            v < t.high -> PollenLevel.MEDIUM_HIGH
            else -> PollenLevel.HIGH
        }
    }

    fun describe(type: PollenType): String {
        val t = thresholds[type] ?: return ""
        return "gering ab ${t.low.toInt()}, mittel ab ${t.medium.toInt()}, hoch ab ${t.high.toInt()} Pollen/m³"
    }
}

/**
 * Zuordnung eines Ortes zu einer DWD-Pollenregion (27 Teilregionen).
 * Vorrang hat das Bundesland; innerhalb des Bundeslandes wird die nächstgelegene
 * Teilregion über Näherungs-Schwerpunkte bestimmt (app-eigene Näherung).
 */
object DwdPollenRegions {
    data class Part(val regionId: Int, val partId: Int, val name: String, val centers: List<Pair<Double, Double>>)

    val parts = listOf(
        Part(10, 11, "Inseln und Marschen", listOf(54.45 to 8.85)),
        Part(10, 12, "Geest, Schleswig-Holstein und Hamburg", listOf(54.1 to 9.9, 53.55 to 10.0)),
        Part(20, -1, "Mecklenburg-Vorpommern", listOf(53.8 to 12.5)),
        Part(30, 31, "Westl. Niedersachsen/Bremen", listOf(52.8 to 7.9, 53.08 to 8.8)),
        Part(30, 32, "Östl. Niedersachsen", listOf(52.4 to 10.2)),
        Part(40, 41, "Rhein.-Westfäl. Tiefland", listOf(51.5 to 6.9)),
        Part(40, 42, "Ostwestfalen", listOf(52.0 to 8.7)),
        Part(40, 43, "Mittelgebirge NRW", listOf(51.1 to 7.9)),
        Part(50, -1, "Brandenburg und Berlin", listOf(52.4 to 13.4)),
        Part(60, 61, "Tiefland Sachsen-Anhalt", listOf(52.0 to 11.7)),
        Part(60, 62, "Harz", listOf(51.75 to 10.75)),
        Part(70, 71, "Tiefland Thüringen", listOf(51.1 to 11.0)),
        Part(70, 72, "Mittelgebirge Thüringen", listOf(50.6 to 10.8)),
        Part(80, 81, "Tiefland Sachsen", listOf(51.3 to 13.2)),
        Part(80, 82, "Mittelgebirge Sachsen", listOf(50.6 to 12.9)),
        Part(90, 91, "Nordhessen und hess. Mittelgebirge", listOf(51.0 to 9.4)),
        Part(90, 92, "Rhein-Main", listOf(50.1 to 8.7)),
        Part(100, 101, "Rhein, Pfalz, Nahe und Mosel", listOf(49.7 to 7.9)),
        Part(100, 102, "Mittelgebirgsbereich Rheinland-Pfalz", listOf(50.35 to 7.2)),
        Part(100, 103, "Saarland", listOf(49.4 to 6.95)),
        Part(110, 111, "Oberrhein und unteres Neckartal", listOf(48.6 to 7.95, 49.4 to 8.6)),
        Part(110, 112, "Hohenlohe/mittlerer Neckar/Oberschwaben", listOf(48.75 to 9.4, 47.95 to 9.6)),
        Part(110, 113, "Mittelgebirge Baden-Württemberg", listOf(48.1 to 8.2, 48.4 to 9.3)),
        Part(120, 121, "Allgäu/Oberbayern/Bay. Wald", listOf(47.65 to 11.2, 47.6 to 10.3, 48.95 to 13.3)),
        Part(120, 122, "Donauniederungen", listOf(48.75 to 11.8)),
        Part(120, 123, "Bayern nördl. der Donau, o. Bayr. Wald, o. Mainfranken", listOf(49.45 to 11.9)),
        Part(120, 124, "Mainfranken", listOf(49.85 to 9.95)),
    )

    private val stateToRegion = mapOf(
        "schleswig-holstein" to 10, "hamburg" to 10,
        "mecklenburg-vorpommern" to 20, "mecklenburg-western pomerania" to 20,
        "niedersachsen" to 30, "lower saxony" to 30, "bremen" to 30,
        "nordrhein-westfalen" to 40, "north rhine-westphalia" to 40,
        "brandenburg" to 50, "berlin" to 50,
        "sachsen-anhalt" to 60, "saxony-anhalt" to 60,
        "thüringen" to 70, "thuringia" to 70,
        "sachsen" to 80, "saxony" to 80,
        "hessen" to 90, "hesse" to 90,
        "rheinland-pfalz" to 100, "rhineland-palatinate" to 100, "saarland" to 100,
        "baden-württemberg" to 110,
        "bayern" to 120, "bavaria" to 120, "freistaat bayern" to 120,
    )

    fun regionIdForState(state: String?): Int? = state?.trim()?.lowercase()?.let { stateToRegion[it] }

    /** Liefert die passende Teilregion oder null außerhalb Deutschlands. */
    fun find(lat: Double, lon: Double, state: String?): Part? {
        val regionId = regionIdForState(state)
        if (regionId == null && !Geo.isInGermanyBox(lat, lon)) return null
        val candidates = if (regionId != null) parts.filter { it.regionId == regionId } else parts
        return candidates.minByOrNull { p -> p.centers.minOf { (cLat, cLon) -> Geo.distanceKm(lat, lon, cLat, cLon) } }
    }
}
