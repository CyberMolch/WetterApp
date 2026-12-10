package de.wetterapp.mobile.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    /** Grobe Box um Deutschland (inkl. Grenzregionen, in denen DWD-Radar und -Modelle gut abdecken). */
    fun isInGermanyBox(lat: Double, lon: Double): Boolean = lat in 47.2..55.1 && lon in 5.8..15.1

    /** Abdeckung des DWD-Radarverbunds (ca. 1100 × 1200 km). */
    fun isInDwdRadarArea(lat: Double, lon: Double): Boolean = lat in 45.6..56.3 && lon in 2.0..18.6

    fun isInEurope(lat: Double, lon: Double): Boolean = lat in 30.0..72.0 && lon in -25.0..45.0

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    private val directions = listOf("N", "NO", "O", "SO", "S", "SW", "W", "NW")

    /** Himmelsrichtung, aus der der Wind kommt (deutsche Kürzel). */
    fun compass(deg: Double?): String {
        if (deg == null) return "–"
        val idx = (((deg % 360) + 360) % 360 / 45.0 + 0.5).toInt() % 8
        return directions[idx]
    }

    fun compassLong(deg: Double?): String = when (compass(deg)) {
        "N" -> "Nord"; "NO" -> "Nordost"; "O" -> "Ost"; "SO" -> "Südost"
        "S" -> "Süd"; "SW" -> "Südwest"; "W" -> "West"; "NW" -> "Nordwest"
        else -> "–"
    }

    /** Auf 4 Nachkommastellen kürzen (Vorgabe MET Norway, schont außerdem die Privatsphäre). */
    fun round4(v: Double): String = String.format(java.util.Locale.ROOT, "%.4f", v)

    /** Cache-Schlüssel: ca. 1 km Raster. */
    fun cacheKey(lat: Double, lon: Double): String = String.format(java.util.Locale.ROOT, "%.2f,%.2f", lat, lon)
}
