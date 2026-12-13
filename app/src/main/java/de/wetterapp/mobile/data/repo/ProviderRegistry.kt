package de.wetterapp.mobile.data.repo

import de.wetterapp.mobile.data.provider.AirQualityProvider
import de.wetterapp.mobile.data.provider.GeocodingProvider
import de.wetterapp.mobile.data.provider.PollenProvider
import de.wetterapp.mobile.data.provider.RadarProvider
import de.wetterapp.mobile.data.provider.SnowProvider
import de.wetterapp.mobile.data.provider.WarningProvider
import de.wetterapp.mobile.data.provider.WeatherProvider
import de.wetterapp.mobile.domain.AppSettings
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.ProviderId

/**
 * Wählt je Funktion die Datenquellen in der richtigen Reihenfolge aus:
 * zuerst der gewählte Anbieter, danach (bei aktiviertem automatischem Wechsel)
 * die übrigen geeigneten Anbieter. Nicht unterstützte Orte werden übersprungen.
 */
class ProviderRegistry(
    val openMeteo: WeatherProvider,
    val brightSky: WeatherProvider,
    val metNorway: WeatherProvider,
    val dwdRadar: RadarProvider,
    val rainViewer: RadarProvider,
    val dwdPollen: PollenProvider,
    val camsPollen: PollenProvider,
    val dwdWarnings: WarningProvider,
    val airQuality: AirQualityProvider,
    val snow: SnowProvider,
    val geocoding: GeocodingProvider,
    val ground: de.wetterapp.mobile.data.provider.openmeteo.OpenMeteoGroundProvider,
) {
    private val weatherAll = listOf(openMeteo, brightSky, metNorway)

    fun weatherChain(s: AppSettings, place: Place): List<WeatherProvider> {
        val auto = if (place.isInGermany) listOf(openMeteo, brightSky, metNorway) else listOf(openMeteo, metNorway)
        val chosen = weatherAll.firstOrNull { it.id == s.weatherProvider }
        val chain = when {
            chosen == null -> auto
            s.autoFallback -> listOf(chosen) + (auto - chosen)
            else -> listOf(chosen)
        }
        return chain.filter { it.supports(place) }.ifEmpty { if (chosen != null && !s.autoFallback) listOf(chosen) else listOf(openMeteo) }
    }

    fun radarChain(s: AppSettings, lat: Double, lon: Double): List<RadarProvider> {
        val auto = if (Geo.isInDwdRadarArea(lat, lon)) listOf(dwdRadar, rainViewer) else listOf(rainViewer)
        val chosen = listOf(dwdRadar, rainViewer).firstOrNull { it.id == s.radarProvider }
        val chain = when {
            chosen == null -> auto
            s.autoFallback -> listOf(chosen) + (auto - chosen)
            else -> listOf(chosen)
        }
        return chain.distinct()
    }

    fun pollenChain(s: AppSettings, place: Place): List<PollenProvider> {
        val auto = if (dwdPollen.supports(place)) listOf(dwdPollen, camsPollen) else listOf(camsPollen)
        val chosen = listOf(dwdPollen, camsPollen).firstOrNull { it.id == s.pollenProvider }
        val chain = when {
            chosen == null -> auto
            s.autoFallback -> listOf(chosen) + (auto - chosen)
            else -> listOf(chosen)
        }
        return chain.filter { it.supports(place) }
    }

    fun warningChain(@Suppress("UNUSED_PARAMETER") s: AppSettings, place: Place): List<WarningProvider> =
        listOf(dwdWarnings).filter { it.supports(place) }

    fun weatherById(id: ProviderId): WeatherProvider? = weatherAll.firstOrNull { it.id == id }
}
