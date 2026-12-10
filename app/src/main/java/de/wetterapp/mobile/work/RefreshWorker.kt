package de.wetterapp.mobile.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.wetterapp.mobile.WetterApp
import de.wetterapp.mobile.domain.PollenLevel
import de.wetterapp.mobile.notify.Notifier
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Periodische Hintergrundaktualisierung (WorkManager). Android bündelt solche Aufträge
 * akkuschonend; Warnungen kommen daher nicht in Echtzeit, sondern im gewählten Intervall
 * (mindestens 15 Minuten, im Ruhezustand ggf. später).
 */
class RefreshWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as WetterApp
        val c = app.container
        val s = c.settings.current()
        return try {
            // GPS-Ort nur aktualisieren, wenn er gewählt ist (keine Hintergrund-Standortberechtigung nötig:
            // es wird nur der letzte bekannte Standort verwendet, sofern die App die Berechtigung hat).
            val place = c.places.selectedPlace.first() ?: return Result.success()
            c.weather.setPlace(place)
            c.weather.refresh(force = false)

            if (s.warningNotifications) {
                val favorites = c.places.favorites.first()
                val toCheck = (listOf(place) + favorites).distinctBy { it.id }.take(6)
                val known = c.settings.notifiedAlertIds().toMutableSet()
                for (p in toCheck) {
                    val alerts = c.weather.alertsFor(p) ?: continue
                    alerts.alerts
                        .filter { it.severity.level >= s.warningMinLevel && (it.expires ?: Long.MAX_VALUE) > System.currentTimeMillis() }
                        .filter { "${p.id}|${it.id}" !in known }
                        .forEach { alert ->
                            Notifier.showWarning(applicationContext, p, alert, p.timezone)
                            known += "${p.id}|${alert.id}"
                        }
                }
                c.settings.setNotifiedAlertIds(known)
            }

            if (s.pollenNotifications) {
                val today = LocalDate.now().toString()
                if (c.settings.pollenNotifiedDay() != today) {
                    val pollen = c.weather.pollenFor(place)
                    val day = pollen?.today
                    val threshold = PollenLevel.fromAppIndex(s.pollenThreshold.toDouble())
                    val high = day?.entries?.filter { (it.level?.dwdValue ?: 0.0) >= threshold.dwdValue }.orEmpty()
                    if (high.isNotEmpty()) {
                        Notifier.showPollen(applicationContext, place, high)
                        c.settings.setPollenNotifiedDay(today)
                    }
                }
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}

object RefreshScheduler {
    private const val NAME = "periodic-refresh"

    fun schedule(context: Context, minutes: Int, notificationsEnabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (minutes <= 0 && !notificationsEnabled) {
            wm.cancelUniqueWork(NAME)
            return
        }
        val interval = minutes.coerceAtLeast(15).toLong()
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(interval, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
