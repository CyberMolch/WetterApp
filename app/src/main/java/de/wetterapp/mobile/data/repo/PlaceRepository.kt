package de.wetterapp.mobile.data.repo

import de.wetterapp.mobile.data.local.PlaceDao
import de.wetterapp.mobile.data.local.SavedPlaceEntity
import de.wetterapp.mobile.data.location.LocationService
import de.wetterapp.mobile.data.prefs.SettingsRepository
import de.wetterapp.mobile.data.provider.GeocodingProvider
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

sealed interface LocationResult {
    data class Ok(val place: Place) : LocationResult
    data object NoPermission : LocationResult
    data object Disabled : LocationResult
    data object Unavailable : LocationResult
}

class PlaceRepository(
    private val dao: PlaceDao,
    private val settings: SettingsRepository,
    private val location: LocationService,
    private val geocoding: GeocodingProvider,
    private val nominatim: de.wetterapp.mobile.data.provider.openmeteo.Nominatim? = null,
) {
    /** Ergänzt Landkreis und Postleitzahl (OpenStreetMap Nominatim), falls die Ortssuche sie nicht liefert. */
    private suspend fun enrich(place: Place): Place {
        val n = nominatim ?: return place
        if (place.district != null && place.postcode != null) return place
        val a = runCatching { n.reverse(place.lat, place.lon) }.getOrNull() ?: return place
        return place.copy(
            district = place.district ?: a.district?.takeIf { it != place.name },
            postcode = place.postcode ?: a.postcode?.substringBefore(';')?.substringBefore(',')?.trim(),
        )
    }

    val favorites: Flow<List<Place>> = dao.observeAll().map { list -> list.map { it.toPlace() } }

    /** Aktuell ausgewählter Ort: Favorit, GPS-Ort oder – falls nichts gewählt – erster sinnvoller Ort. */
    val selectedPlace: Flow<Place?> = combine(settings.settings, favorites, settings.gpsPlace) { s, favs, gps ->
        val id = s.selectedPlaceId
        when {
            id == Place.CURRENT_LOCATION_ID -> gps ?: favs.firstOrNull()
            id != null -> favs.firstOrNull { it.id == id } ?: gps ?: favs.firstOrNull()
            s.useDeviceLocation && gps != null -> gps
            else -> favs.firstOrNull() ?: gps
        }
    }.distinctUntilChanged()

    val gpsPlace: Flow<Place?> = settings.gpsPlace

    suspend fun search(query: String): List<Place> = geocoding.search(query)

    suspend fun addFavorite(place: Place) {
        val stored = if (place.isCurrentLocation) place.copy(id = "fav:${Geo.cacheKey(place.lat, place.lon)}", isCurrentLocation = false) else place
        if (dao.byId(stored.id) == null) dao.upsert(SavedPlaceEntity.from(stored, dao.maxOrder() + 1))
        settings.setSelectedPlace(stored.id)
    }

    suspend fun removeFavorite(id: String) {
        dao.delete(id)
        val s = settings.current()
        if (s.selectedPlaceId == id) settings.setSelectedPlace(null)
    }

    suspend fun reorder(ids: List<String>) = dao.reorder(ids)

    suspend fun select(place: Place) {
        if (place.isCurrentLocation) settings.setSelectedPlace(Place.CURRENT_LOCATION_ID)
        else {
            if (dao.byId(place.id) == null) {
                // Ein manuell gewählter Ort wird in "Meine Orte" übernommen (jederzeit entfernbar).
                dao.upsert(SavedPlaceEntity.from(place, dao.maxOrder() + 1))
            }
            settings.setSelectedPlace(place.id)
            // Landkreis/PLZ nachträglich ergänzen (Reihenfolge bleibt erhalten)
            val stored = dao.byId(place.id)
            if (stored != null && (stored.district == null || stored.postcode == null)) {
                val e = enrich(stored.toPlace())
                if (e.district != stored.district || e.postcode != stored.postcode) {
                    dao.upsert(stored.copy(district = e.district, postcode = e.postcode))
                }
            }
        }
    }

    suspend fun isFavorite(id: String): Boolean = dao.byId(id) != null

    /** Ermittelt den Gerätestandort, benennt ihn und speichert ihn als GPS-Ort. */
    suspend fun refreshDeviceLocation(selectIt: Boolean = false): LocationResult {
        if (!location.hasPermission()) return LocationResult.NoPermission
        if (!location.isLocationEnabled()) return LocationResult.Disabled
        val loc = location.currentLocation() ?: return LocationResult.Unavailable
        val previous = settings.gpsPlace.first()
        val place = if (previous != null && Geo.distanceKm(previous.lat, previous.lon, loc.latitude, loc.longitude) < 1.5) {
            previous
        } else {
            val named = location.reverseGeocode(loc.latitude, loc.longitude)
            // Zeitzone/Höhe über die Ortssuche ergänzen, falls möglich.
            val enriched = runCatching {
                geocoding.search(named.name).minByOrNull { Geo.distanceKm(it.lat, it.lon, named.lat, named.lon) }
                    ?.takeIf { Geo.distanceKm(it.lat, it.lon, named.lat, named.lon) < 25 }
            }.getOrNull()
            // Kein Nominatim für den Gerätestandort: der Standort geht nur an die Wetterdienste.
            named.copy(
                timezone = enriched?.timezone,
                elevation = enriched?.elevation,
                region = named.region ?: enriched?.region,
                countryCode = named.countryCode ?: enriched?.countryCode,
                district = named.district ?: enriched?.district,
            )
        }
        settings.setGpsPlace(place)
        if (selectIt) settings.setSelectedPlace(Place.CURRENT_LOCATION_ID)
        return LocationResult.Ok(place)
    }

    fun hasLocationPermission() = location.hasPermission()
}
