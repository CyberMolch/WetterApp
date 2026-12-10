@file:Suppress("PropertyName")

package de.wetterapp.mobile.data.provider.brightsky

import de.wetterapp.mobile.data.provider.ProviderUnavailableException
import de.wetterapp.mobile.data.provider.WarningProvider
import de.wetterapp.mobile.data.provider.WeatherProvider
import de.wetterapp.mobile.data.provider.openmeteo.OpenMeteo
import de.wetterapp.mobile.domain.AlertSeverity
import de.wetterapp.mobile.domain.AlertsData
import de.wetterapp.mobile.domain.Astronomy
import de.wetterapp.mobile.domain.CurrentWeather
import de.wetterapp.mobile.domain.DailyPoint
import de.wetterapp.mobile.domain.FeelsLike
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.HourlyPoint
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.WeatherAlert
import de.wetterapp.mobile.domain.WeatherCapabilities
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WeatherData
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import retrofit2.http.GET
import retrofit2.http.Query
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** https://brightsky.dev – freie JSON-API für Open Data des Deutschen Wetterdienstes. */
interface BrightSkyApi {
    @GET("current_weather")
    suspend fun current(@Query("lat") lat: String, @Query("lon") lon: String, @Query("tz") tz: String): BsCurrentResponse

    @GET("weather")
    suspend fun weather(
        @Query("lat") lat: String,
        @Query("lon") lon: String,
        @Query("date") date: String,
        @Query("last_date") lastDate: String,
        @Query("tz") tz: String,
    ): BsWeatherResponse

    @GET("alerts")
    suspend fun alerts(@Query("lat") lat: String, @Query("lon") lon: String, @Query("tz") tz: String): BsAlertsResponse
}

@Serializable
data class BsSource(val id: Int = 0, val station_name: String? = null, val observation_type: String? = null, val distance: Double? = null)

@Serializable
data class BsCurrent(
    val timestamp: String = "",
    val cloud_cover: Double? = null,
    val condition: String? = null,
    val dew_point: Double? = null,
    val icon: String? = null,
    val pressure_msl: Double? = null,
    val relative_humidity: Double? = null,
    val temperature: Double? = null,
    val visibility: Double? = null,
    val precipitation_60: Double? = null,
    val wind_direction_10: Double? = null,
    val wind_speed_10: Double? = null,
    val wind_gust_speed_10: Double? = null,
)

@Serializable
data class BsCurrentResponse(val weather: BsCurrent? = null, val sources: List<BsSource> = emptyList())

@Serializable
data class BsHour(
    val timestamp: String = "",
    val cloud_cover: Double? = null,
    val condition: String? = null,
    val dew_point: Double? = null,
    val icon: String? = null,
    val pressure_msl: Double? = null,
    val relative_humidity: Double? = null,
    val temperature: Double? = null,
    val visibility: Double? = null,
    val precipitation: Double? = null,
    val sunshine: Double? = null,
    val wind_direction: Double? = null,
    val wind_speed: Double? = null,
    val wind_gust_speed: Double? = null,
    val precipitation_probability: Double? = null,
)

@Serializable
data class BsWeatherResponse(val weather: List<BsHour> = emptyList(), val sources: List<BsSource> = emptyList())

@Serializable
data class BsAlert(
    val id: Long = 0,
    val alert_id: String = "",
    val status: String? = null,
    val effective: String? = null,
    val onset: String? = null,
    val expires: String? = null,
    val category: String? = null,
    val severity: String? = null,
    val event_code: Int? = null,
    val event_de: String? = null,
    val event_en: String? = null,
    val headline_de: String? = null,
    val description_de: String? = null,
    val instruction_de: String? = null,
)

@Serializable
data class BsLocation(val warn_cell_id: Long? = null, val name: String? = null, val district: String? = null, val state: String? = null)

@Serializable
data class BsAlertsResponse(val alerts: List<BsAlert> = emptyList(), val location: BsLocation? = null)

internal fun parseIso(s: String?): Long? = s?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

class BrightSkyWeatherProvider(client: OkHttpClient) : WeatherProvider {
    override val id = ProviderId.BRIGHT_SKY
    override val name = "DWD (Bright Sky)"
    private val api = OpenMeteo.retrofit(client, "https://api.brightsky.dev/", BrightSkyApi::class.java)

    override fun supports(place: Place) = place.isInGermany || Geo.isInGermanyBox(place.lat, place.lon)

    override suspend fun fetch(place: Place): WeatherData = coroutineScope {
        if (!supports(place)) throw ProviderUnavailableException("DWD-Vorhersagen über Bright Sky gibt es nur für Deutschland.")
        val tz = place.timezone ?: "Europe/Berlin"
        val zone = runCatching { ZoneId.of(tz) }.getOrDefault(ZoneId.of("Europe/Berlin"))
        val today = LocalDate.now(zone)
        val lat = Geo.round4(place.lat)
        val lon = Geo.round4(place.lon)
        val currentAsync = async { runCatching { api.current(lat, lon, tz) }.getOrNull() }
        val weather = api.weather(lat, lon, today.toString(), today.plusDays(10).toString(), tz)
        val cur = currentAsync.await()
        if (weather.weather.isEmpty()) throw ProviderUnavailableException("Bright Sky liefert für diesen Ort keine Vorhersage.")

        val hourly = weather.weather.mapNotNull { h ->
            val t = parseIso(h.timestamp) ?: return@mapNotNull null
            HourlyPoint(
                time = t,
                temperature = h.temperature,
                feelsLike = FeelsLike.compute(h.temperature, h.wind_speed, h.relative_humidity),
                condition = WeatherCondition.fromBrightSky(h.icon, h.condition, h.precipitation, h.cloud_cover),
                isDay = when {
                    h.icon?.endsWith("-day") == true -> true
                    h.icon?.endsWith("-night") == true -> false
                    else -> Astronomy.sunAltitudeDeg(t, place.lat, place.lon) > -0.833
                },
                precipitation = h.precipitation,
                precipitationProbability = h.precipitation_probability,
                windSpeed = h.wind_speed,
                windGust = h.wind_gust_speed,
                windDirection = h.wind_direction,
                cloudCover = h.cloud_cover,
                pressure = h.pressure_msl,
                humidity = h.relative_humidity,
            )
        }.sortedBy { it.time }

        val daily = hourly.groupBy { java.time.Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
            .filter { it.value.size >= 12 }
            .toSortedMap()
            .map { (date, hours) ->
                val noon = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                val sun = Astronomy.sunTimes(noon, place.lat, place.lon)
                val dayHours = hours.filter { it.isDay }.ifEmpty { hours }
                val sunshineMin = weather.weather.filter {
                    val t = parseIso(it.timestamp)
                    t != null && java.time.Instant.ofEpochMilli(t).atZone(zone).toLocalDate() == date
                }.mapNotNull { it.sunshine }
                DailyPoint(
                    date = date.toString(),
                    tempMin = hours.mapNotNull { it.temperature }.minOrNull(),
                    tempMax = hours.mapNotNull { it.temperature }.maxOrNull(),
                    condition = WeatherCondition.dominant(dayHours.map { it.condition }),
                    precipitationSum = hours.mapNotNull { it.precipitation }.takeIf { it.isNotEmpty() }?.sum(),
                    precipitationProbabilityMax = hours.mapNotNull { it.precipitationProbability }.maxOrNull(),
                    windSpeedMax = hours.mapNotNull { it.windSpeed }.maxOrNull(),
                    windGustMax = hours.mapNotNull { it.windGust }.maxOrNull(),
                    windDirectionDominant = hours.mapNotNull { it.windDirection }.takeIf { it.isNotEmpty() }?.average(),
                    sunrise = sun.sunrise,
                    sunset = sun.sunset,
                    daylightDuration = sun.daylightMillis?.div(1000.0),
                    sunshineDuration = sunshineMin.takeIf { it.isNotEmpty() }?.sum()?.times(60),
                )
            }

        val now = System.currentTimeMillis()
        val nearest = hourly.minByOrNull { kotlin.math.abs(it.time - now) }
        val w = cur?.weather
        val current = if (w != null) {
            val t = parseIso(w.timestamp) ?: now
            CurrentWeather(
                time = t,
                temperature = w.temperature,
                feelsLike = FeelsLike.compute(w.temperature, w.wind_speed_10, w.relative_humidity),
                feelsLikeComputed = true,
                condition = WeatherCondition.fromBrightSky(w.icon, w.condition, w.precipitation_60, w.cloud_cover),
                isDay = if (w.icon?.endsWith("-night") == true) false
                else if (w.icon?.endsWith("-day") == true) true
                else Astronomy.sunAltitudeDeg(t, place.lat, place.lon) > -0.833,
                humidity = w.relative_humidity,
                windSpeed = w.wind_speed_10,
                windDirection = w.wind_direction_10,
                windGust = w.wind_gust_speed_10,
                pressure = w.pressure_msl,
                cloudCover = w.cloud_cover,
                precipitation = w.precipitation_60,
                visibility = w.visibility,
                dewPoint = w.dew_point,
                stationName = cur.sources.firstOrNull()?.station_name,
            )
        } else nearest?.let {
            CurrentWeather(
                time = it.time, temperature = it.temperature, feelsLike = it.feelsLike, feelsLikeComputed = true,
                condition = it.condition, isDay = it.isDay, humidity = it.humidity, windSpeed = it.windSpeed,
                windDirection = it.windDirection, windGust = it.windGust, pressure = it.pressure,
                cloudCover = it.cloudCover, precipitation = it.precipitation,
            )
        }
        WeatherData(
            providerId = ProviderId.BRIGHT_SKY.name,
            providerName = "DWD",
            attribution = "Wetterdaten: Deutscher Wetterdienst (DWD, Open Data), bereitgestellt über brightsky.dev",
            lat = place.lat,
            lon = place.lon,
            timezone = tz,
            elevation = place.elevation,
            fetchedAt = now,
            current = current,
            hourly = hourly,
            daily = daily,
            capabilities = WeatherCapabilities(
                hourlyHours = 240, dailyDays = daily.size, uvIndex = false, snowfall = false, snowDepth = false,
                feelsLike = true, precipitationProbability = true, gusts = true, pressure = true, sunshine = true,
            ),
            notes = listOfNotNull(
                "Gefühlte Temperatur von der App berechnet (Windchill/Hitzeindex).",
                "Sonnenauf- und -untergang lokal berechnet.",
                w?.let { "Aktuelle Werte: Station ${cur.sources.firstOrNull()?.station_name ?: "unbekannt"}" },
            ),
        )
    }
}

class BrightSkyWarningProvider(client: OkHttpClient) : WarningProvider {
    override val id = ProviderId.BRIGHT_SKY
    private val api = OpenMeteo.retrofit(client, "https://api.brightsky.dev/", BrightSkyApi::class.java)

    override fun supports(place: Place) = place.isInGermany || Geo.isInGermanyBox(place.lat, place.lon)

    override suspend fun fetch(place: Place): AlertsData {
        if (!supports(place)) {
            return AlertsData("DWD", System.currentTimeMillis(), null, emptyList(), supported = false)
        }
        val r = api.alerts(Geo.round4(place.lat), Geo.round4(place.lon), place.timezone ?: "Europe/Berlin")
        val region = r.location?.let { listOfNotNull(it.name, it.state).distinct().joinToString(", ") }
        val alerts = r.alerts.filter { it.status == null || it.status.equals("actual", true) }.map { a ->
            WeatherAlert(
                id = a.alert_id.ifBlank { a.id.toString() },
                event = a.event_de ?: a.event_en ?: "Wetterwarnung",
                headline = a.headline_de ?: a.event_de ?: "Amtliche Warnung",
                description = a.description_de.orEmpty(),
                instruction = a.instruction_de,
                severity = AlertSeverity.parse(a.severity),
                onset = parseIso(a.onset),
                expires = parseIso(a.expires),
                effective = parseIso(a.effective),
                region = region,
                source = "Deutscher Wetterdienst",
                eventCode = a.event_code,
            )
        }.sortedWith(compareByDescending<WeatherAlert> { it.severity.level }.thenBy { it.onset ?: 0L })
        return AlertsData("DWD (via Bright Sky)", System.currentTimeMillis(), region, alerts, supported = true)
    }
}
