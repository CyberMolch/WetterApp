package de.wetterapp.mobile.domain

import kotlinx.serialization.Serializable

/** Ein Ort (gespeicherter Favorit, Suchergebnis oder GPS-Standort). */
@Serializable
data class Place(
    val id: String,
    val name: String,
    val region: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val lat: Double,
    val lon: Double,
    val elevation: Double? = null,
    val timezone: String? = null,
    val postcode: String? = null,
    val isCurrentLocation: Boolean = false,
    /** Landkreis/Bezirk (z. B. „Landkreis Wittenberg“), sofern bekannt. */
    val district: String? = null,
) {
    /** "Garmisch-Partenkirchen, Bayern" */
    val title: String get() = if (!region.isNullOrBlank() && region != name) "$name, $region" else name

    val isInGermany: Boolean
        get() = countryCode?.equals("DE", ignoreCase = true) ?: Geo.isInGermanyBox(lat, lon)

    companion object {
        const val CURRENT_LOCATION_ID = "gps"
    }
}

@Serializable
data class CurrentWeather(
    val time: Long,
    val temperature: Double? = null,
    val feelsLike: Double? = null,
    val feelsLikeComputed: Boolean = false,
    val condition: WeatherCondition = WeatherCondition.UNKNOWN,
    val isDay: Boolean = true,
    val humidity: Double? = null,
    val windSpeed: Double? = null, // km/h
    val windDirection: Double? = null, // Grad
    val windGust: Double? = null, // km/h
    val pressure: Double? = null, // hPa
    val cloudCover: Double? = null, // %
    val precipitation: Double? = null, // mm
    val uvIndex: Double? = null,
    val visibility: Double? = null, // m
    val dewPoint: Double? = null,
    val stationName: String? = null,
)

@Serializable
data class HourlyPoint(
    val time: Long,
    val temperature: Double? = null,
    val feelsLike: Double? = null,
    val condition: WeatherCondition = WeatherCondition.UNKNOWN,
    val isDay: Boolean = true,
    val precipitation: Double? = null, // mm
    val precipitationProbability: Double? = null, // %
    val snowfall: Double? = null, // cm
    val windSpeed: Double? = null,
    val windGust: Double? = null,
    val windDirection: Double? = null,
    val cloudCover: Double? = null,
    val pressure: Double? = null,
    val humidity: Double? = null,
    val uvIndex: Double? = null,
    val freezingLevel: Double? = null, // m
    val snowDepth: Double? = null, // m
)

@Serializable
data class DailyPoint(
    val date: String, // ISO yyyy-MM-dd (lokal)
    val tempMin: Double? = null,
    val tempMax: Double? = null,
    val condition: WeatherCondition = WeatherCondition.UNKNOWN,
    val precipitationSum: Double? = null,
    val precipitationProbabilityMax: Double? = null,
    val snowfallSum: Double? = null,
    val windSpeedMax: Double? = null,
    val windGustMax: Double? = null,
    val windDirectionDominant: Double? = null,
    val uvIndexMax: Double? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val daylightDuration: Double? = null, // s
    val sunshineDuration: Double? = null, // s
)

/** Welche Werte ein Anbieter tatsächlich liefert – die UI zeigt nur Vorhandenes an. */
@Serializable
data class WeatherCapabilities(
    val hourlyHours: Int,
    val dailyDays: Int,
    val uvIndex: Boolean,
    val snowfall: Boolean,
    val snowDepth: Boolean,
    val feelsLike: Boolean,
    val precipitationProbability: Boolean,
    val gusts: Boolean,
    val pressure: Boolean,
    val sunshine: Boolean,
)

@Serializable
data class WeatherData(
    val providerId: String,
    val providerName: String,
    val attribution: String,
    val lat: Double,
    val lon: Double,
    val timezone: String,
    val elevation: Double? = null,
    val fetchedAt: Long,
    val current: CurrentWeather? = null,
    val hourly: List<HourlyPoint> = emptyList(),
    val daily: List<DailyPoint> = emptyList(),
    val capabilities: WeatherCapabilities,
    val notes: List<String> = emptyList(),
)

@Serializable
data class AqSample(
    val time: Long,
    val europeanAqi: Double? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val no2: Double? = null,
    val o3: Double? = null,
    val so2: Double? = null,
    val co: Double? = null,
    val dust: Double? = null,
)

@Serializable
data class AirQualityData(
    val providerName: String,
    val attribution: String,
    val fetchedAt: Long,
    val timezone: String,
    val current: AqSample? = null,
    val hourly: List<AqSample> = emptyList(),
)

@Serializable
data class WeatherAlert(
    val id: String,
    val event: String,
    val headline: String,
    val description: String,
    val instruction: String? = null,
    val severity: AlertSeverity,
    val onset: Long? = null,
    val expires: Long? = null,
    val effective: Long? = null,
    val region: String? = null,
    val source: String,
    val eventCode: Int? = null,
)

@Serializable
enum class AlertSeverity(val level: Int, val label: String) {
    MINOR(1, "Wetterwarnung"),
    MODERATE(2, "Markante Wetterwarnung"),
    SEVERE(3, "Unwetterwarnung"),
    EXTREME(4, "Extreme Unwetterwarnung"),
    UNKNOWN(0, "Hinweis");

    companion object {
        fun parse(s: String?): AlertSeverity = when (s?.lowercase()) {
            "minor" -> MINOR
            "moderate" -> MODERATE
            "severe" -> SEVERE
            "extreme" -> EXTREME
            else -> UNKNOWN
        }
    }
}

@Serializable
data class AlertsData(
    val providerName: String,
    val fetchedAt: Long,
    val regionName: String? = null,
    val alerts: List<WeatherAlert> = emptyList(),
    val supported: Boolean = true,
)

@Serializable
data class SnowPoint(val time: Long, val depthM: Double? = null, val snowfallCm: Double? = null, val freezingLevelM: Double? = null)

@Serializable
data class MountainRef(val name: String, val lat: Double, val lon: Double, val elevation: Double)

@Serializable
data class SkiArea(
    val id: String,
    val name: String,
    val lat: Double,
    val lon: Double,
    val distanceKm: Double,
    val website: String? = null,
    val subtitle: String? = null,
)

@Serializable
data class SnowData(
    val providerName: String,
    val attribution: String,
    val fetchedAt: Long,
    val timezone: String,
    val valleyElevation: Double? = null,
    val valleyDepthCm: Double? = null,
    val mountain: MountainRef? = null,
    val mountainDepthCm: Double? = null,
    val newSnow24hCm: Double? = null,
    val expectedSnow24hCm: Double? = null,
    val expectedSnow72hCm: Double? = null,
    val freezingLevelM: Double? = null,
    val history: List<SnowPoint> = emptyList(),
    val mountainHistory: List<SnowPoint> = emptyList(),
    val dailySnowfall: List<DateValue> = emptyList(),
    val measured: Boolean = false,
)

@Serializable
data class DateValue(val date: String, val value: Double? = null)

@Serializable
data class RadarFrame(val time: Long, val isForecast: Boolean, val tileUrl: String)

@Serializable
data class RadarTimeline(
    val providerId: String,
    val providerName: String,
    val attribution: String,
    val frames: List<RadarFrame>,
    val tileSize: Int,
    val maxZoom: Float,
    val legendUrl: String? = null,
    val supportsSnow: Boolean = false,
    val productLabel: String,
    val fetchedAt: Long,
)
