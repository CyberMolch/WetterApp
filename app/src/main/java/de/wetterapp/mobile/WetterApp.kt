package de.wetterapp.mobile

import android.app.Application
import androidx.work.Configuration
import de.wetterapp.mobile.notify.Notifier
import de.wetterapp.mobile.work.RefreshScheduler
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre

class WetterApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(android.util.Log.WARN).build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MapLibre.getInstance(this)
        Notifier.createChannels(this)

        // Ortwechsel → Daten laden.
        container.appScope.launch {
            container.places.selectedPlace.collect { place -> container.weather.setPlace(place) }
        }
        // Hintergrundaktualisierung an Einstellungen koppeln.
        container.appScope.launch {
            container.settings.settings
                .map { Triple(it.refreshMinutes, it.warningNotifications, it.pollenNotifications) }
                .distinctUntilChanged()
                .collect { (minutes, warn, pollen) ->
                    RefreshScheduler.schedule(this@WetterApp, minutes, warn || pollen)
                }
        }
        container.appScope.launch { runCatching { container.weather.pruneCache() } }
    }
}
