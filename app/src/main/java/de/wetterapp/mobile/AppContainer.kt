package de.wetterapp.mobile

import android.content.Context
import de.wetterapp.mobile.data.local.AppDatabase
import de.wetterapp.mobile.data.local.RoomRawCache
import de.wetterapp.mobile.data.location.LocationService
import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.prefs.SettingsRepository
import de.wetterapp.mobile.data.provider.brightsky.BrightSkyWarningProvider
import de.wetterapp.mobile.data.provider.brightsky.BrightSkyWeatherProvider
import de.wetterapp.mobile.data.provider.dwd.DwdPollenProvider
import de.wetterapp.mobile.data.provider.dwd.DwdRadarProvider
import de.wetterapp.mobile.data.provider.metno.MetNorwayProvider
import de.wetterapp.mobile.data.provider.openmeteo.OpenMeteoAirQualityProvider
import de.wetterapp.mobile.data.provider.openmeteo.OpenMeteoGeocoding
import de.wetterapp.mobile.data.provider.openmeteo.OpenMeteoPollenProvider
import de.wetterapp.mobile.data.provider.openmeteo.OpenMeteoSnowProvider
import de.wetterapp.mobile.data.provider.openmeteo.OpenMeteoWeatherProvider
import de.wetterapp.mobile.data.provider.rainviewer.RainViewerProvider
import de.wetterapp.mobile.data.repo.PlaceRepository
import de.wetterapp.mobile.data.repo.ProviderRegistry
import de.wetterapp.mobile.data.repo.WeatherRepository
import de.wetterapp.mobile.data.update.UpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Einfache manuelle Dependency Injection. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val http = Http.client(context)
    val database = AppDatabase.create(context)
    val settings = SettingsRepository(context)
    val locationService = LocationService(context)
    val network = de.wetterapp.mobile.data.net.NetworkMonitor(context)

    val registry = ProviderRegistry(
        openMeteo = OpenMeteoWeatherProvider(http),
        brightSky = BrightSkyWeatherProvider(http),
        metNorway = MetNorwayProvider(http, RoomRawCache(database.cache())),
        dwdRadar = DwdRadarProvider(http),
        rainViewer = RainViewerProvider(http),
        dwdPollen = DwdPollenProvider(http),
        camsPollen = OpenMeteoPollenProvider(http),
        dwdWarnings = BrightSkyWarningProvider(http),
        airQuality = OpenMeteoAirQualityProvider(http),
        snow = OpenMeteoSnowProvider(http),
        geocoding = OpenMeteoGeocoding(http),
        ground = de.wetterapp.mobile.data.provider.openmeteo.OpenMeteoGroundProvider(http),
    )

    val places = PlaceRepository(
        database.places(), settings, locationService, registry.geocoding,
        de.wetterapp.mobile.data.provider.openmeteo.Nominatim(http),
    )
    val weather = WeatherRepository(registry, database.cache(), settings, appScope)
    val updates = UpdateChecker(context, http)
}
