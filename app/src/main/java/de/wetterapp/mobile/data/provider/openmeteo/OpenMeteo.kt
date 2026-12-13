@file:Suppress("PropertyName")

package de.wetterapp.mobile.data.provider.openmeteo

import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.provider.AirQualityProvider
import de.wetterapp.mobile.data.provider.GeocodingProvider
import de.wetterapp.mobile.data.provider.PollenProvider
import de.wetterapp.mobile.data.provider.ProviderUnavailableException
import de.wetterapp.mobile.data.provider.WeatherProvider
import de.wetterapp.mobile.domain.AirQualityData
import de.wetterapp.mobile.domain.AqSample
import de.wetterapp.mobile.domain.CurrentWeather
import de.wetterapp.mobile.domain.DailyPoint
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.GroundData
import de.wetterapp.mobile.domain.MinutePoint
import de.wetterapp.mobile.domain.SoilPoint
import de.wetterapp.mobile.domain.HourlyPoint
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.PollenConcentrationScale
import de.wetterapp.mobile.domain.PollenData
import de.wetterapp.mobile.domain.PollenDay
import de.wetterapp.mobile.domain.PollenEntry
import de.wetterapp.mobile.domain.PollenScale
import de.wetterapp.mobile.domain.PollenType
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.WeatherCapabilities
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WeatherData
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// ---------------------------------------------------------------------------
// API-Definitionen (https://open-meteo.com/en/docs)
// ---------------------------------------------------------------------------

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") lat: String,
        @Query("longitude") lon: String,
        @Query("current") current: String?,
        @Query("hourly") hourly: String?,
        @Query("daily") daily: String?,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 16,
        @Query("past_days") pastDays: Int = 1,
        @Query("timeformat") timeFormat: String = "unixtime",
        @Query("elevation") elevation: String? = null,
        @Query("minutely_15") minutely15: String? = null,
        @Query("forecast_minutely_15") forecastMinutely15: Int? = null,
    ): OmForecast
}

interface OpenMeteoAirApi {
    @GET("v1/air-quality")
    suspend fun airQuality(
        @Query("latitude") lat: String,
        @Query("longitude") lon: String,
        @Query("current") current: String?,
        @Query("hourly") hourly: String,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 5,
        @Query("past_days") pastDays: Int = 1,
        @Query("timeformat") timeFormat: String = "unixtime",
        @Query("domains") domains: String = "auto",
    ): OmAir
}

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 20,
        @Query("language") language: String = "de",
        @Query("format") format: String = "json",
    ): OmGeoResponse
}

@Serializable
data class OmForecast(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val elevation: Double? = null,
    val timezone: String = "GMT",
    val utc_offset_seconds: Int = 0,
    val current: OmCurrent? = null,
    val hourly: OmHourly? = null,
    val daily: OmDaily? = null,
    val minutely_15: OmMinutely? = null,
)

@Serializable
data class OmMinutely(
    val time: List<Long> = emptyList(),
    val precipitation: List<Double?>? = null,
    val snowfall: List<Double?>? = null,
)

@Serializable
data class OmCurrent(
    val time: Long = 0,
    val temperature_2m: Double? = null,
    val relative_humidity_2m: Double? = null,
    val apparent_temperature: Double? = null,
    val is_day: Int? = null,
    val precipitation: Double? = null,
    val weather_code: Int? = null,
    val cloud_cover: Double? = null,
    val pressure_msl: Double? = null,
    val wind_speed_10m: Double? = null,
    val wind_direction_10m: Double? = null,
    val wind_gusts_10m: Double? = null,
    val uv_index: Double? = null,
    val visibility: Double? = null,
    val dew_point_2m: Double? = null,
)

@Serializable
data class OmHourly(
    val time: List<Long> = emptyList(),
    val temperature_2m: List<Double?>? = null,
    val apparent_temperature: List<Double?>? = null,
    val relative_humidity_2m: List<Double?>? = null,
    val precipitation_probability: List<Double?>? = null,
    val precipitation: List<Double?>? = null,
    val snowfall: List<Double?>? = null,
    val weather_code: List<Int?>? = null,
    val cloud_cover: List<Double?>? = null,
    val pressure_msl: List<Double?>? = null,
    val wind_speed_10m: List<Double?>? = null,
    val wind_direction_10m: List<Double?>? = null,
    val wind_gusts_10m: List<Double?>? = null,
    val uv_index: List<Double?>? = null,
    val is_day: List<Int?>? = null,
    val freezing_level_height: List<Double?>? = null,
    val snow_depth: List<Double?>? = null,
    val soil_temperature_0cm: List<Double?>? = null,
    val soil_temperature_6cm: List<Double?>? = null,
    val soil_temperature_18cm: List<Double?>? = null,
    val soil_temperature_54cm: List<Double?>? = null,
    val soil_moisture_0_to_1cm: List<Double?>? = null,
    val soil_moisture_1_to_3cm: List<Double?>? = null,
)

@Serializable
data class OmDaily(
    val time: List<Long> = emptyList(),
    val weather_code: List<Int?>? = null,
    val temperature_2m_max: List<Double?>? = null,
    val temperature_2m_min: List<Double?>? = null,
    val precipitation_sum: List<Double?>? = null,
    val precipitation_probability_max: List<Double?>? = null,
    val snowfall_sum: List<Double?>? = null,
    val wind_speed_10m_max: List<Double?>? = null,
    val wind_gusts_10m_max: List<Double?>? = null,
    val wind_direction_10m_dominant: List<Double?>? = null,
    val uv_index_max: List<Double?>? = null,
    val sunrise: List<Long?>? = null,
    val sunset: List<Long?>? = null,
    val daylight_duration: List<Double?>? = null,
    val sunshine_duration: List<Double?>? = null,
)

@Serializable
data class OmAir(
    val timezone: String = "GMT",
    val utc_offset_seconds: Int = 0,
    val current: OmAirCurrent? = null,
    val hourly: OmAirHourly? = null,
)

@Serializable
data class OmAirCurrent(
    val time: Long = 0,
    val european_aqi: Double? = null,
    val pm10: Double? = null,
    val pm2_5: Double? = null,
    val nitrogen_dioxide: Double? = null,
    val ozone: Double? = null,
    val sulphur_dioxide: Double? = null,
    val carbon_monoxide: Double? = null,
    val dust: Double? = null,
)

@Serializable
data class OmAirHourly(
    val time: List<Long> = emptyList(),
    val european_aqi: List<Double?>? = null,
    val pm10: List<Double?>? = null,
    val pm2_5: List<Double?>? = null,
    val nitrogen_dioxide: List<Double?>? = null,
    val ozone: List<Double?>? = null,
    val sulphur_dioxide: List<Double?>? = null,
    val carbon_monoxide: List<Double?>? = null,
    val dust: List<Double?>? = null,
    val alder_pollen: List<Double?>? = null,
    val birch_pollen: List<Double?>? = null,
    val grass_pollen: List<Double?>? = null,
    val mugwort_pollen: List<Double?>? = null,
    val ragweed_pollen: List<Double?>? = null,
)

@Serializable
data class OmGeoResponse(val results: List<OmGeoResult>? = null)

@Serializable
data class OmGeoResult(
    val id: Long = 0,
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val elevation: Double? = null,
    val country_code: String? = null,
    val country: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
    val timezone: String? = null,
    val postcodes: List<String>? = null,
)

// ---------------------------------------------------------------------------

object OpenMeteo {
    const val ATTRIBUTION = "Wetterdaten: Open-Meteo.com (CC BY 4.0), nichtkommerzielle Nutzung"
    private val jsonType = "application/json".toMediaType()

    fun <T> retrofit(client: OkHttpClient, baseUrl: String, api: Class<T>): T = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(Http.json.asConverterFactory(jsonType))
        .build()
        .create(api)

    fun dateOf(epochSec: Long, offsetSec: Int): String =
        Instant.ofEpochSecond(epochSec + offsetSec).atOffset(ZoneOffset.UTC).toLocalDate().toString()

    fun <T> List<T?>?.at(i: Int): T? = this?.getOrNull(i)
}

class OpenMeteoWeatherProvider(client: OkHttpClient) : WeatherProvider {
    override val id = ProviderId.OPEN_METEO
    override val name = "Open-Meteo"
    private val api = OpenMeteo.retrofit(client, "https://api.open-meteo.com/", OpenMeteoForecastApi::class.java)

    override fun supports(place: Place) = true

    override suspend fun fetch(place: Place): WeatherData {
        val r = api.forecast(
            lat = Geo.round4(place.lat),
            lon = Geo.round4(place.lon),
            current = CURRENT,
            hourly = HOURLY,
            daily = DAILY,
        )
        return map(r)
    }

    private fun map(r: OmForecast): WeatherData {
        val h = r.hourly
        val hourly = if (h == null) emptyList() else h.time.indices.map { i ->
            with(OpenMeteo) {
                HourlyPoint(
                    time = h.time[i] * 1000,
                    temperature = h.temperature_2m.at(i),
                    feelsLike = h.apparent_temperature.at(i),
                    condition = WeatherCondition.fromWmo(h.weather_code.at(i)),
                    isDay = (h.is_day.at(i) ?: 1) == 1,
                    precipitation = h.precipitation.at(i),
                    precipitationProbability = h.precipitation_probability.at(i),
                    snowfall = h.snowfall.at(i),
                    windSpeed = h.wind_speed_10m.at(i),
                    windGust = h.wind_gusts_10m.at(i),
                    windDirection = h.wind_direction_10m.at(i),
                    cloudCover = h.cloud_cover.at(i),
                    pressure = h.pressure_msl.at(i),
                    humidity = h.relative_humidity_2m.at(i),
                    uvIndex = h.uv_index.at(i),
                    freezingLevel = h.freezing_level_height.at(i),
                    snowDepth = h.snow_depth.at(i),
                )
            }
        }
        val d = r.daily
        val daily = if (d == null) emptyList() else d.time.indices.map { i ->
            with(OpenMeteo) {
                DailyPoint(
                    date = dateOf(d.time[i], r.utc_offset_seconds),
                    tempMin = d.temperature_2m_min.at(i),
                    tempMax = d.temperature_2m_max.at(i),
                    condition = WeatherCondition.fromWmo(d.weather_code.at(i)),
                    precipitationSum = d.precipitation_sum.at(i),
                    precipitationProbabilityMax = d.precipitation_probability_max.at(i),
                    snowfallSum = d.snowfall_sum.at(i),
                    windSpeedMax = d.wind_speed_10m_max.at(i),
                    windGustMax = d.wind_gusts_10m_max.at(i),
                    windDirectionDominant = d.wind_direction_10m_dominant.at(i),
                    uvIndexMax = d.uv_index_max.at(i),
                    sunrise = d.sunrise.at(i)?.times(1000),
                    sunset = d.sunset.at(i)?.times(1000),
                    daylightDuration = d.daylight_duration.at(i),
                    sunshineDuration = d.sunshine_duration.at(i),
                )
            }
        }
        val c = r.current
        val current = c?.let {
            CurrentWeather(
                time = it.time * 1000,
                temperature = it.temperature_2m,
                feelsLike = it.apparent_temperature,
                condition = WeatherCondition.fromWmo(it.weather_code),
                isDay = (it.is_day ?: 1) == 1,
                humidity = it.relative_humidity_2m,
                windSpeed = it.wind_speed_10m,
                windDirection = it.wind_direction_10m,
                windGust = it.wind_gusts_10m,
                pressure = it.pressure_msl,
                cloudCover = it.cloud_cover,
                precipitation = it.precipitation,
                uvIndex = it.uv_index,
                visibility = it.visibility,
                dewPoint = it.dew_point_2m,
            )
        }
        val today = LocalDate.now(java.time.ZoneId.of(r.timezone.ifBlank { "UTC" })).toString()
        return WeatherData(
            providerId = ProviderId.OPEN_METEO.name,
            providerName = name,
            attribution = OpenMeteo.ATTRIBUTION,
            lat = r.latitude,
            lon = r.longitude,
            timezone = r.timezone,
            elevation = r.elevation,
            fetchedAt = System.currentTimeMillis(),
            current = current,
            hourly = hourly,
            // past_days=1 liefert gestern mit – für die Tagesliste ab heute.
            daily = daily.filter { it.date >= today },
            capabilities = WeatherCapabilities(
                hourlyHours = 384, dailyDays = 16, uvIndex = true, snowfall = true, snowDepth = true,
                feelsLike = true, precipitationProbability = true, gusts = true, pressure = true, sunshine = true,
            ),
        )
    }

    companion object {
        const val CURRENT = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
            "weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,visibility,dew_point_2m"
        const val HOURLY = "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability," +
            "precipitation,snowfall,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m," +
            "wind_gusts_10m,uv_index,is_day,freezing_level_height,snow_depth"
        const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum," +
            "precipitation_probability_max,snowfall_sum,wind_speed_10m_max,wind_gusts_10m_max," +
            "wind_direction_10m_dominant,uv_index_max,sunrise,sunset,daylight_duration,sunshine_duration"
    }
}

/**
 * Boden- und Kurzfristdaten (Open-Meteo, kostenlos, ohne Schlüssel): Modell-Bodentemperatur in 0/6/18/54 cm,
 * Bodenfeuchte der obersten Zentimeter und Niederschlag in 15-Minuten-Schritten (für „Beste Trockenzeit“).
 */
class OpenMeteoGroundProvider(client: OkHttpClient) {
    private val api = OpenMeteo.retrofit(client, "https://api.open-meteo.com/", OpenMeteoForecastApi::class.java)

    suspend fun fetch(place: Place): GroundData {
        val r = api.forecast(
            lat = Geo.round4(place.lat), lon = Geo.round4(place.lon),
            current = null,
            hourly = "soil_temperature_0cm,soil_temperature_6cm,soil_temperature_18cm,soil_temperature_54cm," +
                "soil_moisture_0_to_1cm,soil_moisture_1_to_3cm",
            daily = null, forecastDays = 2, pastDays = 0,
            minutely15 = "precipitation,snowfall", forecastMinutely15 = 64,
        )
        val h = r.hourly
        val soil = if (h == null) emptyList() else h.time.indices.map { i ->
            with(OpenMeteo) {
                SoilPoint(
                    time = h.time[i] * 1000,
                    temp0 = h.soil_temperature_0cm.at(i),
                    temp6 = h.soil_temperature_6cm.at(i),
                    temp18 = h.soil_temperature_18cm.at(i),
                    temp54 = h.soil_temperature_54cm.at(i),
                    moisture0to1 = h.soil_moisture_0_to_1cm.at(i),
                    moisture1to3 = h.soil_moisture_1_to_3cm.at(i),
                )
            }
        }
        val m = r.minutely_15
        val minutely = if (m == null) emptyList() else m.time.indices.map { i ->
            with(OpenMeteo) { MinutePoint(m.time[i] * 1000, m.precipitation.at(i), m.snowfall.at(i)) }
        }
        if (soil.none { it.temp0 != null } && minutely.isEmpty()) throw ProviderUnavailableException("Keine Bodendaten verfügbar.")
        return GroundData(
            providerName = "Open-Meteo (Modell)",
            attribution = "Boden & 15-Minuten-Niederschlag: Open-Meteo.com (CC BY 4.0), Modellwerte",
            fetchedAt = System.currentTimeMillis(),
            timezone = r.timezone,
            soil = soil,
            minutely = minutely,
        )
    }
}

class OpenMeteoAirQualityProvider(client: OkHttpClient) : AirQualityProvider {
    override val id = ProviderId.CAMS
    private val api = OpenMeteo.retrofit(client, "https://air-quality-api.open-meteo.com/", OpenMeteoAirApi::class.java)

    override suspend fun fetch(place: Place): AirQualityData {
        val vars = "european_aqi,pm10,pm2_5,nitrogen_dioxide,ozone,sulphur_dioxide,carbon_monoxide,dust"
        val r = api.airQuality(Geo.round4(place.lat), Geo.round4(place.lon), current = vars, hourly = vars)
        val h = r.hourly
        val hourly = if (h == null) emptyList() else h.time.indices.map { i ->
            with(OpenMeteo) {
                AqSample(
                    time = h.time[i] * 1000,
                    europeanAqi = h.european_aqi.at(i),
                    pm25 = h.pm2_5.at(i),
                    pm10 = h.pm10.at(i),
                    no2 = h.nitrogen_dioxide.at(i),
                    o3 = h.ozone.at(i),
                    so2 = h.sulphur_dioxide.at(i),
                    co = h.carbon_monoxide.at(i),
                    dust = h.dust.at(i),
                )
            }
        }
        val c = r.current?.let {
            AqSample(it.time * 1000, it.european_aqi, it.pm2_5, it.pm10, it.nitrogen_dioxide, it.ozone, it.sulphur_dioxide, it.carbon_monoxide, it.dust)
        }
        return AirQualityData(
            providerName = "Open-Meteo (Copernicus CAMS)",
            attribution = "Luftqualität: Open-Meteo.com, Copernicus Atmosphere Monitoring Service (CAMS)",
            fetchedAt = System.currentTimeMillis(),
            timezone = r.timezone,
            current = c,
            hourly = hourly,
        )
    }
}

/** Pollen aus dem CAMS-Europamodell (nur Europa, nur während der Saison). */
class OpenMeteoPollenProvider(client: OkHttpClient) : PollenProvider {
    override val id = ProviderId.CAMS
    private val api = OpenMeteo.retrofit(client, "https://air-quality-api.open-meteo.com/", OpenMeteoAirApi::class.java)

    override fun supports(place: Place) = Geo.isInEurope(place.lat, place.lon)

    override suspend fun fetch(place: Place): PollenData {
        if (!supports(place)) throw ProviderUnavailableException("Pollendaten von CAMS gibt es nur für Europa.")
        val r = api.airQuality(
            Geo.round4(place.lat), Geo.round4(place.lon), current = null,
            hourly = "alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,ragweed_pollen",
            forecastDays = 4, pastDays = 0, domains = "cams_europe",
        )
        val h = r.hourly ?: throw ProviderUnavailableException("Keine Pollendaten verfügbar.")
        val byDay = h.time.indices.groupBy { OpenMeteo.dateOf(h.time[it], r.utc_offset_seconds) }
        val labels = listOf("Heute", "Morgen", "Übermorgen", "In 3 Tagen")
        val days = byDay.entries.sortedBy { it.key }.take(4).mapIndexed { dayIdx, (date, idx) ->
            fun max(list: List<Double?>?): Double? = idx.mapNotNull { list?.getOrNull(it) }.maxOrNull()
            val values = mapOf(
                PollenType.ERLE to max(h.alder_pollen),
                PollenType.BIRKE to max(h.birch_pollen),
                PollenType.GRAESER to max(h.grass_pollen),
                PollenType.BEIFUSS to max(h.mugwort_pollen),
                PollenType.AMBROSIA to max(h.ragweed_pollen),
            )
            val entries = PollenType.entries.map { t ->
                if (t.openMeteoKey == null) PollenEntry(t, available = false)
                else {
                    val v = values[t]
                    PollenEntry(t, level = PollenConcentrationScale.level(t, v), concentration = v, available = v != null)
                }
            }
            PollenDay(date, labels.getOrElse(dayIdx) { date }, entries)
        }
        return PollenData(
            providerName = "Open-Meteo (CAMS)",
            attribution = "Pollen: Copernicus Atmosphere Monitoring Service via Open-Meteo.com (Modelldaten)",
            fetchedAt = System.currentTimeMillis(),
            scale = PollenScale.CAMS_CONCENTRATION,
            days = days,
        )
    }
}

class OpenMeteoGeocoding(client: OkHttpClient) : GeocodingProvider {
    private val api = OpenMeteo.retrofit(client, "https://geocoding-api.open-meteo.com/", OpenMeteoGeocodingApi::class.java)

    override suspend fun search(query: String): List<Place> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        return api.search(q).results.orEmpty().map {
            Place(
                id = "om:${it.id}",
                name = it.name,
                region = it.admin1,
                country = it.country,
                countryCode = it.country_code,
                lat = it.latitude,
                lon = it.longitude,
                elevation = it.elevation,
                timezone = it.timezone,
                postcode = it.postcodes?.firstOrNull(),
                district = it.admin2,
            )
        }
    }
}
