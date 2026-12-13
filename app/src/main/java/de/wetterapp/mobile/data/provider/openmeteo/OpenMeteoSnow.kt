package de.wetterapp.mobile.data.provider.openmeteo

import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.provider.SnowProvider
import de.wetterapp.mobile.domain.DateValue
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.MountainRef
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.SkiArea
import de.wetterapp.mobile.domain.SnowData
import de.wetterapp.mobile.domain.SnowPoint
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import java.net.URLEncoder

/**
 * Schneehöhe und Schneefall aus Open-Meteo-Modelldaten (modelliert, nicht gemessen).
 * Der Bergwert nutzt den höchsten Gipfel im Umkreis von 15 km aus OpenStreetMap (Overpass)
 * und fragt das Modell auf dessen Höhe ab.
 */
class OpenMeteoSnowProvider(private val client: OkHttpClient) : SnowProvider {
    private val api = OpenMeteo.retrofit(client, "https://api.open-meteo.com/", OpenMeteoForecastApi::class.java)
    private val overpass = Overpass(client)

    private val nominatim = Nominatim(client)

    override suspend fun fetch(place: Place, skiArea: SkiArea?): SnowData = coroutineScope {
        val valley = async { query(place.lat, place.lon, null) }
        if (skiArea != null) {
            // Gewähltes Skigebiet/Berg als Bergwert (Modellhöhe des Punktes)
            val m = runCatching { query(skiArea.lat, skiArea.lon, null) }.getOrNull()
            val ref = m?.let { MountainRef(skiArea.name, skiArea.lat, skiArea.lon, it.elevation ?: 0.0) }
            return@coroutineScope build(valley.await(), m, ref, place.elevation)
        }
        // Ohne Auswahl: höchster Gipfel im Umkreis von 15 km – im Flachland (< 250 m) übersprungen,
        // insgesamt höchstens 10 s, damit die Schneekachel nie hängen bleibt.
        val peak = if ((place.elevation ?: 1000.0) < 250.0) null else withTimeoutOrNull(10_000) {
            runCatching { overpass.highestPeak(place.lat, place.lon, 15_000) }
                .onFailure { android.util.Log.w("WetterApp", "Gipfelsuche fehlgeschlagen: ${it.message}") }
                .getOrNull()
        }
        val mountain = peak?.takeIf { it.elevation > (place.elevation ?: 0.0) + 300 }?.let { p ->
            async { runCatching { query(p.lat, p.lon, p.elevation) }.getOrNull() }
        }
        build(valley.await(), mountain?.await(), peak, place.elevation)
    }

    override suspend fun searchSkiAreas(query: String, near: Place?): List<SkiArea> = nominatim.search(query, near)

    override suspend fun snowAt(lat: Double, lon: Double, name: String): SnowData {
        val r = query(lat, lon, null)
        return build(r, null, null, r.elevation)
    }

    override suspend fun skiAreas(lat: Double, lon: Double): List<SkiArea> =
        withTimeoutOrNull(20_000) { overpass.skiAreas(lat, lon, 40_000) }
            ?: throw java.io.IOException("Zeitüberschreitung bei der Umkreissuche")

    private suspend fun query(lat: Double, lon: Double, elevation: Double?): OmForecast = api.forecast(
        lat = Geo.round4(lat), lon = Geo.round4(lon),
        current = null,
        hourly = "snow_depth,snowfall,freezing_level_height",
        daily = "snowfall_sum",
        forecastDays = 7, pastDays = 7,
        elevation = elevation?.let { String.format(java.util.Locale.ROOT, "%.0f", it) },
    )

    private fun series(r: OmForecast): List<SnowPoint> {
        val h = r.hourly ?: return emptyList()
        return h.time.indices.map { i ->
            SnowPoint(
                time = h.time[i] * 1000,
                depthM = h.snow_depth?.getOrNull(i),
                snowfallCm = h.snowfall?.getOrNull(i),
                freezingLevelM = h.freezing_level_height?.getOrNull(i),
            )
        }
    }

    private fun build(valley: OmForecast, mountain: OmForecast?, peak: MountainRef?, placeElevation: Double?): SnowData {
        val now = System.currentTimeMillis()
        val pts = series(valley)
        val currentIdx = pts.indexOfLast { it.time <= now }.coerceAtLeast(0)
        val current = pts.getOrNull(currentIdx)
        fun sumSnow(from: Long, to: Long) = pts.filter { it.time in from until to }.mapNotNull { it.snowfallCm }
            .takeIf { it.isNotEmpty() }?.sum()

        val mPts = mountain?.let { series(it) }.orEmpty()
        val mCurrent = mPts.lastOrNull { it.time <= now }
        val d = valley.daily
        val dailySnow = d?.time?.indices?.map { i ->
            DateValue(OpenMeteo.dateOf(d.time[i], valley.utc_offset_seconds), d.snowfall_sum?.getOrNull(i))
        }.orEmpty()
        return SnowData(
            providerName = "Open-Meteo (Modell)",
            attribution = OpenMeteo.ATTRIBUTION + (if (peak != null) "; Gipfeldaten © OpenStreetMap-Mitwirkende (ODbL)" else ""),
            fetchedAt = now,
            timezone = valley.timezone,
            valleyElevation = valley.elevation ?: placeElevation,
            valleyDepthCm = current?.depthM?.times(100),
            mountain = if (mCurrent != null) peak else null,
            mountainDepthCm = mCurrent?.depthM?.times(100),
            newSnow24hCm = sumSnow(now - 86_400_000L, now),
            expectedSnow24hCm = sumSnow(now, now + 86_400_000L),
            expectedSnow72hCm = sumSnow(now, now + 3 * 86_400_000L),
            freezingLevelM = current?.freezingLevelM,
            history = pts,
            mountainHistory = mPts,
            dailySnowfall = dailySnow,
            measured = false,
        )
    }
}

@Serializable
data class OverpassResponse(val elements: List<OverpassElement> = emptyList())

@Serializable
data class OverpassElement(
    val type: String = "",
    val id: Long = 0,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassCenter? = null,
    val tags: JsonObject? = null,
)

@Serializable
data class OverpassCenter(val lat: Double, val lon: Double)

/** OpenStreetMap-Abfragen über die öffentliche Overpass-API (sparsam, mit App-Kennung). */
class Overpass(private val client: OkHttpClient) {
    private val endpoints = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
    )

    /** Fragt die öffentlichen Overpass-Instanzen nacheinander ab (je max. 12 s). */
    private suspend fun run(query: String): OverpassResponse {
        // Leerzeichen als %20 (nicht "+"), sonst lehnt Overpass die Abfrage ab.
        val data = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
        var last: Throwable? = null
        for (e in endpoints) {
            try {
                val text = withTimeout(12_000) { Http.getString(client, "$e?data=$data") }
                return Http.json.decodeFromString(OverpassResponse.serializer(), text)
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException && t !is kotlinx.coroutines.TimeoutCancellationException) throw t
                android.util.Log.w("WetterApp", "Overpass $e fehlgeschlagen: ${t.message}")
                last = t
            }
        }
        throw last ?: IllegalStateException("Overpass nicht erreichbar")
    }

    private fun OverpassElement.tag(key: String): String? = tags?.get(key)?.jsonPrimitive?.contentOrNull

    suspend fun highestPeak(lat: Double, lon: Double, radiusM: Int): MountainRef? {
        val q = "[out:json][timeout:20];node[\"natural\"=\"peak\"][\"ele\"](around:$radiusM,$lat,$lon);out body 300;"
        return run(q).elements.mapNotNull { e ->
            val ele = e.tag("ele")?.replace(",", ".")?.filter { it.isDigit() || it == '.' }?.toDoubleOrNull()
            val la = e.lat
            val lo = e.lon
            if (ele == null || la == null || lo == null) null
            else MountainRef(e.tag("name:de") ?: e.tag("name") ?: "Gipfel", la, lo, ele)
        }.maxByOrNull { it.elevation }
    }

    suspend fun skiAreas(lat: Double, lon: Double, radiusM: Int): List<SkiArea> {
        val q = "[out:json][timeout:25];(way[\"landuse\"=\"winter_sports\"][\"name\"](around:$radiusM,$lat,$lon);" +
            "relation[\"landuse\"=\"winter_sports\"][\"name\"](around:$radiusM,$lat,$lon););out tags center 80;"
        return run(q).elements.mapNotNull { e ->
            val c = e.center ?: return@mapNotNull null
            val name = e.tag("name:de") ?: e.tag("name") ?: return@mapNotNull null
            SkiArea(
                id = "${e.type}/${e.id}", name = name, lat = c.lat, lon = c.lon,
                distanceKm = Geo.distanceKm(lat, lon, c.lat, c.lon), website = e.tag("website"),
            )
        }.distinctBy { it.name }.sortedBy { it.distanceKm }
    }
}

@Serializable
data class NominatimResult(
    val place_id: Long = 0,
    val lat: String = "0",
    val lon: String = "0",
    val name: String? = null,
    val display_name: String = "",
    val category: String? = null,
    val type: String? = null,
)

/**
 * Ortssuche über OpenStreetMap Nominatim (nur bei ausdrücklicher Suche, keine Autovervollständigung –
 * gemäß Nutzungsrichtlinie, mit App-Kennung). Skigebiete werden vor anderen Treffern einsortiert.
 */
class Nominatim(private val client: OkHttpClient) {
    suspend fun search(query: String, near: Place?): List<SkiArea> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=15&accept-language=de&q=" +
            URLEncoder.encode(q, "UTF-8").replace("+", "%20")
        val text = withTimeout(15_000) { Http.getString(client, url) }
        val list = Http.json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(NominatimResult.serializer()), text)
        return list.mapNotNull { r ->
            val la = r.lat.toDoubleOrNull() ?: return@mapNotNull null
            val lo = r.lon.toDoubleOrNull() ?: return@mapNotNull null
            val name = r.name?.takeIf { it.isNotBlank() } ?: r.display_name.substringBefore(',')
            SkiArea(
                id = "osm:${r.place_id}", name = name, lat = la, lon = lo,
                distanceKm = near?.let { Geo.distanceKm(it.lat, it.lon, la, lo) } ?: 0.0,
                subtitle = listOfNotNull(
                    when {
                        r.type == "winter_sports" -> "Skigebiet"
                        r.type == "peak" -> "Berg"
                        r.category == "aerialway" -> "Seilbahn/Lift"
                        else -> null
                    },
                    r.display_name.split(',').drop(1).take(3).joinToString(",").trim().takeIf { it.isNotEmpty() },
                ).joinToString(" • "),
            )
        }.sortedWith(compareByDescending<SkiArea> { it.subtitle?.startsWith("Skigebiet") == true || it.subtitle?.startsWith("Berg") == true })
    }

    /**
     * Landkreis und Postleitzahl zu Koordinaten (Rückwärtssuche, einmalig je gewähltem Ort).
     * Liefert null bei Fehler oder Zeitüberschreitung – die Anzeige fällt dann auf das Bundesland zurück.
     */
    suspend fun reverse(lat: Double, lon: Double): NominatimAddress? {
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=14&addressdetails=1&accept-language=de" +
            "&lat=${Geo.round4(lat)}&lon=${Geo.round4(lon)}"
        val text = withTimeout(8_000) { Http.getString(client, url) }
        return Http.json.decodeFromString(NominatimReverse.serializer(), text).address
    }
}

@Serializable
data class NominatimReverse(val address: NominatimAddress? = null)

@Serializable
data class NominatimAddress(
    val county: String? = null,
    val city_district: String? = null,
    val city: String? = null,
    val state_district: String? = null,
    val postcode: String? = null,
) {
    /** Landkreis; bei kreisfreien Städten die Stadt selbst. */
    val district: String? get() = county ?: state_district
}
