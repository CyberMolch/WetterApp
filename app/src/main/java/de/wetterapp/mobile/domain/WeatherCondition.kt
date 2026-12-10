package de.wetterapp.mobile.domain

import kotlinx.serialization.Serializable

/**
 * Einheitlicher Wetterzustand für alle Anbieter.
 * [severity] dient zur Auswahl des "maßgeblichen" Zustands eines Tages.
 */
@Serializable
enum class WeatherCondition(val label: String, val shortLabel: String, val severity: Int) {
    CLEAR("Klar", "Sonnig", 0),
    MOSTLY_CLEAR("Überwiegend klar", "Heiter", 1),
    PARTLY_CLOUDY("Teilweise bewölkt", "Heiter", 2),
    CLOUDY("Bewölkt", "Bewölkt", 3),
    OVERCAST("Bedeckt", "Bedeckt", 4),
    FOG("Nebel", "Nebel", 5),
    DRIZZLE("Nieselregen", "Niesel", 6),
    RAIN_LIGHT("Leichter Regen", "Leichter Regen", 7),
    RAIN_SHOWERS("Regenschauer", "Schauer", 8),
    RAIN("Regen", "Regen", 9),
    RAIN_HEAVY("Starker Regen", "Starkregen", 11),
    FREEZING_RAIN("Gefrierender Regen", "Glatteisregen", 14),
    SLEET("Schneeregen", "Schneeregen", 10),
    SNOW_LIGHT("Leichter Schneefall", "Leichter Schnee", 10),
    SNOW_SHOWERS("Schneeschauer", "Schneeschauer", 11),
    SNOW("Schneefall", "Schneefall", 12),
    SNOW_HEAVY("Starker Schneefall", "Starker Schneefall", 13),
    THUNDERSTORM("Gewitter", "Gewitter", 15),
    HAIL("Gewitter mit Hagel", "Hagel", 16),
    WIND("Windig", "Windig", 3),
    UNKNOWN("Keine Angabe", "–", -1);

    val isSnowy: Boolean get() = this == SNOW || this == SNOW_LIGHT || this == SNOW_HEAVY || this == SNOW_SHOWERS
    val isRainy: Boolean get() = this == RAIN || this == RAIN_LIGHT || this == RAIN_HEAVY || this == RAIN_SHOWERS || this == DRIZZLE || this == FREEZING_RAIN
    val isPrecipitation: Boolean get() = isSnowy || isRainy || this == SLEET || this == THUNDERSTORM || this == HAIL

    companion object {
        /** WMO-Wettercodes (Open-Meteo). */
        fun fromWmo(code: Int?): WeatherCondition = when (code) {
            null -> UNKNOWN
            0 -> CLEAR
            1 -> MOSTLY_CLEAR
            2 -> PARTLY_CLOUDY
            3 -> OVERCAST
            45, 48 -> FOG
            51, 53, 55 -> DRIZZLE
            56, 57, 66, 67 -> FREEZING_RAIN
            61 -> RAIN_LIGHT
            63 -> RAIN
            65 -> RAIN_HEAVY
            71 -> SNOW_LIGHT
            73 -> SNOW
            75 -> SNOW_HEAVY
            77 -> SNOW_LIGHT
            80, 81 -> RAIN_SHOWERS
            82 -> RAIN_HEAVY
            85 -> SNOW_SHOWERS
            86 -> SNOW_HEAVY
            95 -> THUNDERSTORM
            96, 99 -> HAIL
            else -> UNKNOWN
        }

        /** Bright Sky: icon + condition + Niederschlag (mm/h). */
        fun fromBrightSky(icon: String?, condition: String?, precipitation: Double?, cloudCover: Double?): WeatherCondition {
            val p = precipitation ?: 0.0
            return when (condition) {
                "thunderstorm" -> THUNDERSTORM
                "hail" -> HAIL
                "sleet" -> SLEET
                "snow" -> when {
                    p >= 2.0 -> SNOW_HEAVY
                    p >= 0.6 -> SNOW
                    else -> SNOW_LIGHT
                }
                "rain" -> when {
                    p >= 4.0 -> RAIN_HEAVY
                    p >= 1.0 -> RAIN
                    p > 0.0 -> RAIN_LIGHT
                    else -> RAIN_LIGHT
                }
                "fog" -> FOG
                else -> when (icon) {
                    "clear-day", "clear-night" -> CLEAR
                    "partly-cloudy-day", "partly-cloudy-night" -> PARTLY_CLOUDY
                    "cloudy" -> if ((cloudCover ?: 100.0) >= 90) OVERCAST else CLOUDY
                    "fog" -> FOG
                    "wind" -> WIND
                    "rain" -> RAIN
                    "sleet" -> SLEET
                    "snow" -> SNOW
                    "hail" -> HAIL
                    "thunderstorm" -> THUNDERSTORM
                    else -> fromCloudCover(cloudCover)
                }
            }
        }

        fun fromCloudCover(cloudCover: Double?): WeatherCondition = when {
            cloudCover == null -> UNKNOWN
            cloudCover < 12.5 -> CLEAR
            cloudCover < 37.5 -> MOSTLY_CLEAR
            cloudCover < 62.5 -> PARTLY_CLOUDY
            cloudCover < 87.5 -> CLOUDY
            else -> OVERCAST
        }

        /** MET Norway symbol_code, z. B. "lightsnowshowers_day". */
        fun fromMetNo(symbol: String?): WeatherCondition {
            if (symbol == null) return UNKNOWN
            val base = symbol.substringBefore('_')
            return when (base) {
                "clearsky" -> CLEAR
                "fair" -> MOSTLY_CLEAR
                "partlycloudy" -> PARTLY_CLOUDY
                "cloudy" -> OVERCAST
                "fog" -> FOG
                "lightrain" -> RAIN_LIGHT
                "rain" -> RAIN
                "heavyrain" -> RAIN_HEAVY
                "lightrainshowers", "rainshowers" -> RAIN_SHOWERS
                "heavyrainshowers" -> RAIN_HEAVY
                "lightsleet", "sleet", "heavysleet", "lightsleetshowers", "sleetshowers", "heavysleetshowers" -> SLEET
                "lightsnow" -> SNOW_LIGHT
                "snow" -> SNOW
                "heavysnow" -> SNOW_HEAVY
                "lightsnowshowers", "snowshowers" -> SNOW_SHOWERS
                "heavysnowshowers" -> SNOW_HEAVY
                else -> if (base.contains("thunder")) THUNDERSTORM else UNKNOWN
            }
        }

        /** Maßgeblicher Zustand mehrerer Stunden (z. B. für eine Tageszusammenfassung). */
        fun dominant(conditions: List<WeatherCondition>): WeatherCondition {
            val known = conditions.filter { it != UNKNOWN }
            if (known.isEmpty()) return UNKNOWN
            val precip = known.filter { it.isPrecipitation }
            // Niederschlag gilt als maßgeblich, wenn er in mindestens 3 Stunden auftritt.
            if (precip.size >= 3) return precip.maxBy { it.severity }
            // Sonst häufigster Bewölkungszustand.
            return known.filter { !it.isPrecipitation }.ifEmpty { known }
                .groupingBy { it }.eachCount().maxBy { it.value }.key
        }
    }
}
