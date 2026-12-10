@file:Suppress("PropertyName")

package de.wetterapp.mobile.data.provider.metno

import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.net.HttpException
import de.wetterapp.mobile.data.provider.RawCache
import de.wetterapp.mobile.data.provider.RawEntry
import de.wetterapp.mobile.data.provider.WeatherProvider
import de.wetterapp.mobile.domain.Astronomy
import de.wetterapp.mobile.domain.CurrentWeather
import de.wetterapp.mobile.domain.DailyPoint
import de.wetterapp.mobile.domain.FeelsLike
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.HourlyPoint
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.WeatherCapabilities
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class MetResponse(val properties: MetProperties = MetProperties())

@Serializable
data class MetProperties(val timeseries: List<MetStep> = emptyList())

@Serializable
data class MetStep(val time: String = "", val data: MetData = MetData())

@Serializable
data class MetData(
    val instant: MetInstant = MetInstant(),
    val next_1_hours: MetPeriod? = null,
    val next_6_hours: MetPeriod? = null,
    val next_12_hours: MetPeriod? = null,
)

@Serializable
data class MetInstant(val details: MetInstantDetails = MetInstantDetails())

@Serializable
data class MetInstantDetails(
    val air_pressure_at_sea_level: Double? = null,
    val air_temperature: Double? = null,
    val cloud_area_fraction: Double? = null,
    val relative_humidity: Double? = null,
    val wind_from_direction: Double? = null,
    val wind_speed: Double? = null, // m/s
    val wind_speed_of_gust: Double? = null, // m/s
    val ultraviolet_index_clear_sky: Double? = null,
    val dew_point_temperature: Double? = null,
)

@Serializable
data class MetPeriod(val summary: MetSummary? = null, val details: MetPeriodDetails? = null)

@Serializable
data class MetSummary(val symbol_code: String? = null)

@Serializable
data class MetPeriodDetails(
    val precipitation_amount: Double? = null,
    val probability_of_precipitation: Double? = null,
    val air_temperature_max: Double? = null,
    val air_temperature_min: Double? = null,
)

/**
 * MET Norway Locationforecast 2.0 (complete). Hält die Nutzungsbedingungen ein:
 * identifizierender User-Agent, max. 4 Nachkommastellen, Caching nach Expires und
 * bedingte Anfragen mit If-Modified-Since.
 */
class MetNorwayProvider(private val client: OkHttpClient, private val cache: RawCache) : WeatherProvider {
    override val id = ProviderId.MET_NORWAY
    override val name = "MET Norway"

    override fun supports(place: Place) = true

    private val httpDate = DateTimeFormatter.RFC_1123_DATE_TIME

    override suspend fun fetch(place: Place): WeatherData {
        val lat = Geo.round4(place.lat)
        val lon = Geo.round4(place.lon)
        val alt = place.elevation?.let { "&altitude=${it.toInt()}" } ?: ""
        val url = "https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=$lat&lon=$lon$alt"
        val key = "metno:$lat,$lon"
        val body = loadWithCache(url, key)
        val r = Http.json.decodeFromString(MetResponse.serializer(), body)
        return map(r, place)
    }

    private suspend fun loadWithCache(url: String, key: String): String = withContext(Dispatchers.IO) {
        val cached = cache.get(key)
        val now = System.currentTimeMillis()
        if (cached != null && cached.expiresAt != null && cached.expiresAt > now) return@withContext cached.body
        // gzip handelt OkHttp automatisch aus (Vorgabe von MET Norway).
        val builder = Request.Builder().url(url)
        cached?.lastModified?.let { builder.header("If-Modified-Since", it) }
        Http.execute(client, builder.build()).use { resp ->
            val expires = resp.header("Expires")?.let { runCatching { ZonedDateTime.parse(it, httpDate).toInstant().toEpochMilli() }.getOrNull() }
            when {
                resp.code == 304 && cached != null -> {
                    cache.put(key, cached.copy(expiresAt = expires ?: (now + 30 * 60_000), fetchedAt = now))
                    cached.body
                }
                resp.isSuccessful -> {
                    val text = resp.body?.string().orEmpty()
                    cache.put(key, RawEntry(text, resp.header("Last-Modified"), expires ?: (now + 30 * 60_000), now))
                    text
                }
                resp.code == 429 && cached != null -> cached.body
                else -> throw HttpException(resp.code, "MET Norway: HTTP ${resp.code}")
            }
        }
    }

    private fun map(r: MetResponse, place: Place): WeatherData {
        val tz = place.timezone ?: ZoneId.systemDefault().id
        val zone = runCatching { ZoneId.of(tz) }.getOrDefault(ZoneId.systemDefault())
        val steps = r.properties.timeseries
        val hourly = steps.mapNotNull { s ->
            val t = runCatching { Instant.parse(s.time).toEpochMilli() }.getOrNull() ?: return@mapNotNull null
            val d = s.data.instant.details
            val period = s.data.next_1_hours ?: s.data.next_6_hours
            val windKmh = d.wind_speed?.times(3.6)
            HourlyPoint(
                time = t,
                temperature = d.air_temperature,
                feelsLike = FeelsLike.compute(d.air_temperature, windKmh, d.relative_humidity),
                condition = WeatherCondition.fromMetNo(period?.summary?.symbol_code),
                isDay = period?.summary?.symbol_code?.let { !it.endsWith("_night") && !it.endsWith("_polartwilight") }
                    ?: (Astronomy.sunAltitudeDeg(t, place.lat, place.lon) > -0.833),
                precipitation = s.data.next_1_hours?.details?.precipitation_amount,
                precipitationProbability = s.data.next_1_hours?.details?.probability_of_precipitation
                    ?: s.data.next_6_hours?.details?.probability_of_precipitation,
                windSpeed = windKmh,
                windGust = d.wind_speed_of_gust?.times(3.6),
                windDirection = d.wind_from_direction,
                cloudCover = d.cloud_area_fraction,
                pressure = d.air_pressure_at_sea_level,
                humidity = d.relative_humidity,
                uvIndex = d.ultraviolet_index_clear_sky,
            )
        }
        // Stündliche Liste nur dort, wo stündliche Schritte vorliegen (ca. 60 h), danach 6-stündlich.
        val daily = hourly.groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
            .toSortedMap()
            .filter { it.value.size >= 3 }
            .map { (date, hours) ->
                val noon = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                val sun = Astronomy.sunTimes(noon, place.lat, place.lon)
                val dateSteps = steps.filter { st ->
                    runCatching { Instant.parse(st.time).atZone(zone).toLocalDate() == date }.getOrDefault(false)
                }
                val precip6 = dateSteps.mapNotNull { st ->
                    st.data.next_1_hours?.details?.precipitation_amount
                }.takeIf { it.isNotEmpty() }?.sum()
                    ?: dateSteps.filter { st -> st.data.next_1_hours == null }.mapNotNull { it.data.next_6_hours?.details?.precipitation_amount }
                        .takeIf { it.isNotEmpty() }?.sum()
                val mins = dateSteps.mapNotNull { it.data.next_6_hours?.details?.air_temperature_min } + hours.mapNotNull { it.temperature }
                val maxs = dateSteps.mapNotNull { it.data.next_6_hours?.details?.air_temperature_max } + hours.mapNotNull { it.temperature }
                DailyPoint(
                    date = date.toString(),
                    tempMin = mins.minOrNull(),
                    tempMax = maxs.maxOrNull(),
                    condition = WeatherCondition.dominant(
                        dateSteps.mapNotNull { (it.data.next_6_hours ?: it.data.next_1_hours)?.summary?.symbol_code }
                            .map { WeatherCondition.fromMetNo(it) },
                    ),
                    precipitationSum = precip6,
                    precipitationProbabilityMax = hours.mapNotNull { it.precipitationProbability }.maxOrNull(),
                    windSpeedMax = hours.mapNotNull { it.windSpeed }.maxOrNull(),
                    windGustMax = hours.mapNotNull { it.windGust }.maxOrNull(),
                    windDirectionDominant = hours.mapNotNull { it.windDirection }.takeIf { it.isNotEmpty() }?.average(),
                    uvIndexMax = hours.mapNotNull { it.uvIndex }.maxOrNull(),
                    sunrise = sun.sunrise,
                    sunset = sun.sunset,
                    daylightDuration = sun.daylightMillis?.div(1000.0),
                )
            }
        val now = System.currentTimeMillis()
        val nearest = hourly.minByOrNull { kotlin.math.abs(it.time - now) }
        return WeatherData(
            providerId = ProviderId.MET_NORWAY.name,
            providerName = name,
            attribution = "Wetterdaten: MET Norway (Norwegisches Meteorologisches Institut), CC BY 4.0, unverändert umgerechnet",
            lat = place.lat,
            lon = place.lon,
            timezone = tz,
            elevation = place.elevation,
            fetchedAt = now,
            current = nearest?.let {
                CurrentWeather(
                    time = it.time, temperature = it.temperature, feelsLike = it.feelsLike, feelsLikeComputed = true,
                    condition = it.condition, isDay = it.isDay, humidity = it.humidity, windSpeed = it.windSpeed,
                    windDirection = it.windDirection, windGust = it.windGust, pressure = it.pressure,
                    cloudCover = it.cloudCover, precipitation = it.precipitation, uvIndex = it.uvIndex,
                )
            },
            hourly = hourly,
            daily = daily,
            capabilities = WeatherCapabilities(
                hourlyHours = 60, dailyDays = daily.size, uvIndex = true, snowfall = false, snowDepth = false,
                feelsLike = true, precipitationProbability = true, gusts = true, pressure = true, sunshine = false,
            ),
            notes = listOf(
                "Ab ca. 60 Stunden liefert MET Norway nur 6-stündliche Werte.",
                "UV-Index für wolkenlosen Himmel (clear sky).",
                "Gefühlte Temperatur von der App berechnet.",
            ),
        )
    }
}
