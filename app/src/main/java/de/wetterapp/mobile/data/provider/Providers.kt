package de.wetterapp.mobile.data.provider

import de.wetterapp.mobile.domain.AirQualityData
import de.wetterapp.mobile.domain.AlertsData
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.PollenData
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.RadarTimeline
import de.wetterapp.mobile.domain.SkiArea
import de.wetterapp.mobile.domain.SnowData
import de.wetterapp.mobile.domain.WeatherData

/**
 * Gemeinsame Schnittstellen aller Datenquellen. Jede Funktion (Wetter, Radar, Pollen,
 * Warnungen, Luftqualität, Schnee) hat eigene, austauschbare Anbieter.
 */
interface WeatherProvider {
    val id: ProviderId
    val name: String
    fun supports(place: Place): Boolean
    suspend fun fetch(place: Place): WeatherData
}

interface RadarProvider {
    val id: ProviderId
    fun supports(lat: Double, lon: Double): Boolean
    suspend fun timeline(): RadarTimeline
}

interface PollenProvider {
    val id: ProviderId
    fun supports(place: Place): Boolean
    suspend fun fetch(place: Place): PollenData
}

interface WarningProvider {
    val id: ProviderId
    fun supports(place: Place): Boolean
    suspend fun fetch(place: Place): AlertsData
}

interface AirQualityProvider {
    val id: ProviderId
    suspend fun fetch(place: Place): AirQualityData
}

interface SnowProvider {
    /** [skiArea] = vom Nutzer gewähltes Skigebiet/Berg; dient als „Berg“-Referenz. */
    suspend fun fetch(place: Place, skiArea: SkiArea?): SnowData
    /** Umkreissuche (OSM/Overpass), nur auf ausdrücklichen Wunsch, mit Zeitlimit. */
    suspend fun skiAreas(lat: Double, lon: Double): List<SkiArea>
    /** Suche nach Name (OSM/Nominatim), z. B. „Fichtelberg“ oder „Garmisch-Classic“. */
    suspend fun searchSkiAreas(query: String, near: Place?): List<SkiArea>
    suspend fun snowAt(lat: Double, lon: Double, name: String): SnowData
}

interface GeocodingProvider {
    suspend fun search(query: String): List<Place>
}

/** Einfacher Rohdaten-Cache für Anbieter mit HTTP-Caching-Vorgaben (MET Norway). */
interface RawCache {
    suspend fun get(key: String): RawEntry?
    suspend fun put(key: String, entry: RawEntry)
}

data class RawEntry(val body: String, val lastModified: String?, val expiresAt: Long?, val fetchedAt: Long)

class ProviderUnavailableException(message: String) : Exception(message)
