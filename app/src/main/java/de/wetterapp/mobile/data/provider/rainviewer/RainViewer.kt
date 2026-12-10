package de.wetterapp.mobile.data.provider.rainviewer

import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.provider.ProviderUnavailableException
import de.wetterapp.mobile.data.provider.RadarProvider
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.RadarFrame
import de.wetterapp.mobile.domain.RadarTimeline
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient

@Serializable
data class RvMaps(val version: String? = null, val generated: Long = 0, val host: String = "", val radar: RvRadar? = null)

@Serializable
data class RvRadar(val past: List<RvFrame> = emptyList(), val nowcast: List<RvFrame> = emptyList())

@Serializable
data class RvFrame(val time: Long = 0, val path: String = "")

/**
 * RainViewer Weather Maps API (weltweit, Vergangenheit 2 h in 10-Minuten-Schritten, max. Zoom 7).
 * Nutzungsbedingungen: kostenlos für private/bildungsbezogene Nutzung, Quellenangabe Pflicht.
 */
class RainViewerProvider(private val client: OkHttpClient) : RadarProvider {
    override val id = ProviderId.RAINVIEWER

    override fun supports(lat: Double, lon: Double) = true

    override suspend fun timeline(): RadarTimeline {
        val maps = Http.json.decodeFromString(RvMaps.serializer(), Http.getString(client, URL))
        val radar = maps.radar ?: throw ProviderUnavailableException("RainViewer liefert derzeit keine Radardaten.")
        val host = maps.host.ifBlank { "https://tilecache.rainviewer.com" }
        // Farbschema 2 ("Universal Blue"), geglättet, Schnee getrennt eingefärbt (Option 1_1).
        fun url(f: RvFrame) = "$host${f.path}/512/{z}/{x}/{y}/2/1_1.png"
        val frames = radar.past.map { RadarFrame(it.time * 1000, false, url(it)) } +
            radar.nowcast.map { RadarFrame(it.time * 1000, true, url(it)) }
        if (frames.isEmpty()) throw ProviderUnavailableException("Keine Radarbilder verfügbar.")
        return RadarTimeline(
            providerId = ProviderId.RAINVIEWER.name,
            providerName = "RainViewer",
            attribution = "Radar: Weather data by RainViewer (rainviewer.com)",
            frames = frames.sortedBy { it.time },
            tileSize = 512,
            maxZoom = 7f,
            legendUrl = null,
            supportsSnow = true,
            productLabel = "Radar-Reflektivität, Schnee separat eingefärbt",
            fetchedAt = System.currentTimeMillis(),
        )
    }

    companion object {
        const val URL = "https://api.rainviewer.com/public/weather-maps.json"
    }
}
