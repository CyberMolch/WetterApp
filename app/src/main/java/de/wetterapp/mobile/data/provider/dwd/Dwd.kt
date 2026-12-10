@file:Suppress("PropertyName")

package de.wetterapp.mobile.data.provider.dwd

import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.provider.PollenProvider
import de.wetterapp.mobile.data.provider.ProviderUnavailableException
import de.wetterapp.mobile.data.provider.RadarProvider
import de.wetterapp.mobile.domain.DwdPollenRegions
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.PollenData
import de.wetterapp.mobile.domain.PollenDay
import de.wetterapp.mobile.domain.PollenEntry
import de.wetterapp.mobile.domain.PollenLevel
import de.wetterapp.mobile.domain.PollenScale
import de.wetterapp.mobile.domain.PollenType
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.RadarFrame
import de.wetterapp.mobile.domain.RadarTimeline
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Serializable
data class DwdPollenFile(
    val last_update: String? = null,
    val next_update: String? = null,
    val sender: String? = null,
    val content: List<DwdPollenRegion> = emptyList(),
)

@Serializable
data class DwdPollenRegion(
    val region_id: Int = 0,
    val region_name: String = "",
    val partregion_id: Int = -1,
    val partregion_name: String = "",
    @SerialName("Pollen") val pollen: Map<String, DwdPollenValues> = emptyMap(),
)

@Serializable
data class DwdPollenValues(val today: String? = null, val tomorrow: String? = null, val dayafter_to: String? = null)

/** DWD Pollenflug-Gefahrenindex (opendata.dwd.de), Aktualisierung werktags ca. 11 Uhr. */
class DwdPollenProvider(private val client: OkHttpClient) : PollenProvider {
    override val id = ProviderId.DWD

    override fun supports(place: Place) = place.isInGermany && Geo.isInGermanyBox(place.lat, place.lon)

    suspend fun load(): DwdPollenFile {
        val text = Http.getString(client, URL)
        return Http.json.decodeFromString(DwdPollenFile.serializer(), text)
    }

    override suspend fun fetch(place: Place): PollenData {
        val part = DwdPollenRegions.find(place.lat, place.lon, place.region)
            ?: throw ProviderUnavailableException("Der DWD-Pollenflug-Gefahrenindex gilt nur für Deutschland.")
        val file = load()
        val region = file.content.firstOrNull { it.region_id == part.regionId && it.partregion_id == part.partId }
            ?: file.content.firstOrNull { it.region_id == part.regionId }
            ?: throw ProviderUnavailableException("Pollenregion nicht gefunden.")
        val zone = ZoneId.of("Europe/Berlin")
        // Bezugstag ist der Ausgabetag laut last_update ("2026-03-12 11:00 Uhr").
        val issued = file.last_update?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now(zone)
        val labels = listOf("Heute", "Morgen", "Übermorgen")
        val days = (0..2).mapNotNull { i ->
            val entries = PollenType.entries.map { t ->
                val v = region.pollen[t.dwdKey]
                val raw = when (i) { 0 -> v?.today; 1 -> v?.tomorrow; else -> v?.dayafter_to }
                val level = PollenLevel.fromDwd(raw)
                PollenEntry(t, level = level, available = level != null)
            }
            if (entries.none { it.available }) null
            else {
                val date = issued.plusDays(i.toLong())
                val today = LocalDate.now(zone)
                val label = when (date) {
                    today -> "Heute"
                    today.plusDays(1) -> "Morgen"
                    today.plusDays(2) -> "Übermorgen"
                    else -> labels[i]
                }
                PollenDay(date.toString(), label, entries)
            }
        }.filter { LocalDate.parse(it.date) >= LocalDate.now(zone) }
        val regionName = if (region.partregion_name.isNotBlank()) "${region.region_name} – ${region.partregion_name}" else region.region_name
        return PollenData(
            providerName = "DWD",
            attribution = "Pollenflug-Gefahrenindex: Deutscher Wetterdienst (Open Data)",
            fetchedAt = System.currentTimeMillis(),
            issuedAt = file.last_update,
            nextUpdate = file.next_update,
            regionName = regionName,
            scale = PollenScale.DWD_INDEX,
            days = days,
        )
    }

    companion object {
        const val URL = "https://opendata.dwd.de/climate_environment/health/alerts/s31fg.json"
    }
}

/**
 * DWD-Niederschlagsradar über den offenen WMS-Dienst (maps.dwd.de, Layer dwd:Niederschlagsradar,
 * Alias für das RV-Produkt inkl. Kurzfristvorhersage bis +2 h, 5-minütig).
 * Die verfügbaren Zeitpunkte werden aus der TIME-Dimension der Capabilities gelesen.
 */
class DwdRadarProvider(private val client: OkHttpClient) : RadarProvider {
    override val id = ProviderId.DWD

    override fun supports(lat: Double, lon: Double) = Geo.isInDwdRadarArea(lat, lon)

    override suspend fun timeline(): RadarTimeline {
        val now = Instant.now()
        // Capabilities können langsam sein – nach 6 s auf berechnete 5-Minuten-Zeitpunkte ausweichen.
        val caps = withTimeoutOrNull(8_000) { runCatching { capabilities() }.getOrNull() }
        val times: List<Instant> = caps?.first?.takeIf { it.isNotEmpty() } ?: fallbackTimes(now)
        // REFERENCE_TIME-Standardwert = letzte echte Radaranalyse; spätere Zeitpunkte sind Vorhersage.
        val latestPast = caps?.second?.takeIf { r -> times.any { it == r } }
            ?: times.filter { !it.isAfter(now) }.maxOrNull() ?: times.min()
        val past = (0..12).map { latestPast.minus(Duration.ofMinutes(10L * it)) }
            .filter { t -> times.any { it == t } || times.size < 3 }
            .sorted()
        val future = times.filter { it.isAfter(latestPast) && it <= latestPast.plus(Duration.ofMinutes(120)) }
            .filter { Duration.between(latestPast, it).toMinutes() % 15 == 0L }
        val frames = (past.map { it to false } + future.map { it to true }).map { (t, fc) ->
            RadarFrame(t.toEpochMilli(), fc, tileUrl(t))
        }
        if (frames.isEmpty()) throw ProviderUnavailableException("Keine Radarzeitpunkte verfügbar.")
        return RadarTimeline(
            providerId = ProviderId.DWD.name,
            providerName = "DWD",
            attribution = "Radar: © Deutscher Wetterdienst",
            frames = frames,
            tileSize = 512,
            maxZoom = 12f,
            legendUrl = LEGEND,
            supportsSnow = false,
            productLabel = "Niederschlagsradar (mm/h)",
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun tileUrl(t: Instant): String =
        "https://maps.dwd.de/geoserver/dwd/wms?service=WMS&version=1.1.1&request=GetMap" +
            "&layers=dwd:Niederschlagsradar&styles=&format=image/png&transparent=true" +
            "&srs=EPSG:3857&width=512&height=512&bbox={bbox-epsg-3857}&time=${t.truncatedTo(ChronoUnit.SECONDS)}"

    /** Zeitachse (TIME-Dimension) und letzte Analysezeit (REFERENCE_TIME-Default) aus den Capabilities. */
    private suspend fun capabilities(): Pair<List<Instant>, Instant?> {
        val xml = Http.getString(client, CAPS)
        val dim = Regex("<Dimension[^>]*name=\"time\"[^>]*>([^<]+)</Dimension>", RegexOption.IGNORE_CASE).find(xml)
            ?.groupValues?.get(1)?.trim()
            ?: Regex("<Extent[^>]*name=\"time\"[^>]*>([^<]+)</Extent>", RegexOption.IGNORE_CASE).find(xml)?.groupValues?.get(1)?.trim()
        val ref = Regex("<Dimension[^>]*name=\"REFERENCE_TIME\"[^>]*default=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(xml)
            ?.groupValues?.get(1)?.let { runCatching { Instant.parse(it) }.getOrNull() }
        return (dim?.let { parseTimeDimension(it) } ?: emptyList()) to ref
    }

    private fun fallbackTimes(now: Instant): List<Instant> {
        val base = now.minus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MINUTES)
        val rounded = base.minusSeconds((base.epochSecond % 300))
        return (0..24).map { rounded.minus(Duration.ofMinutes(5L * it)) }.sorted()
    }

    companion object {
        const val CAPS = "https://maps.dwd.de/geoserver/dwd/Niederschlagsradar/ows?service=WMS&version=1.3.0&request=GetCapabilities"
        const val LEGEND = "https://maps.dwd.de/geoserver/dwd/wms?service=WMS&request=GetLegendGraphic&format=image%2Fpng" +
            "&width=20&height=20&layer=dwd%3ANiederschlagsradar&legend_options=fontColor:0xFFFFFF;fontAntiAliasing:true;bgColor:0x182537"

        /** Unterstützt "a/b/PT5M", Listen "a,b,c" und gemischte Formen. */
        fun parseTimeDimension(dim: String): List<Instant> {
            val out = mutableListOf<Instant>()
            for (part in dim.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                val seg = part.split('/')
                if (seg.size == 3) {
                    val start = runCatching { Instant.parse(seg[0]) }.getOrNull() ?: continue
                    val end = runCatching { Instant.parse(seg[1]) }.getOrNull() ?: continue
                    val step = runCatching { Duration.parse(seg[2]) }.getOrNull() ?: continue
                    if (step.isZero || step.isNegative) continue
                    // Nur die letzten 3 h + Vorhersage berücksichtigen.
                    var t = end
                    val limit = end.minus(Duration.ofHours(5))
                    while (!t.isBefore(start) && t.isAfter(limit)) {
                        out += t
                        t = t.minus(step)
                    }
                } else {
                    runCatching { Instant.parse(seg[0]) }.getOrNull()?.let { out += it }
                }
            }
            return out.distinct().sorted()
        }
    }
}
