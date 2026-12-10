package de.wetterapp.mobile.domain

/** Europäischer Luftqualitätsindex (EAQI, Europäische Umweltagentur), wie von Open-Meteo/CAMS geliefert. */
enum class EaqiLevel(val label: String, val upper: Double, val colorArgb: Long) {
    GOOD("Gut", 20.0, 0xFF50C878),
    FAIR("Akzeptabel", 40.0, 0xFF9BD34A),
    MODERATE("Mäßig", 60.0, 0xFFF0C230),
    POOR("Schlecht", 80.0, 0xFFF98439),
    VERY_POOR("Sehr schlecht", 100.0, 0xFFF94247),
    EXTREMELY_POOR("Extrem schlecht", Double.MAX_VALUE, 0xFF9B3B8F);

    companion object {
        fun of(value: Double?): EaqiLevel? = value?.let { v -> entries.first { v <= it.upper } }
    }
}

object FeelsLike {
    /**
     * Gefühlte Temperatur für Anbieter ohne eigenen Wert:
     * Windchill (DWD/Environment Canada-Formel) bei T ≤ 10 °C und v > 4,8 km/h,
     * Hitzeindex (Rothfusz) bei T ≥ 27 °C, sonst Lufttemperatur.
     */
    fun compute(tempC: Double?, windKmh: Double?, humidity: Double?): Double? {
        if (tempC == null) return null
        val v = windKmh ?: 0.0
        if (tempC <= 10.0 && v > 4.8) {
            val vp = Math.pow(v, 0.16)
            return 13.12 + 0.6215 * tempC - 11.37 * vp + 0.3965 * tempC * vp
        }
        if (tempC >= 27.0 && humidity != null) {
            val t = tempC * 9 / 5 + 32
            val r = humidity
            val hi = -42.379 + 2.04901523 * t + 10.14333127 * r - 0.22475541 * t * r -
                6.83783e-3 * t * t - 5.481717e-2 * r * r + 1.22874e-3 * t * t * r +
                8.5282e-4 * t * r * r - 1.99e-6 * t * t * r * r
            return (hi - 32) * 5 / 9
        }
        return tempC
    }
}
