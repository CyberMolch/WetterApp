package de.wetterapp.mobile.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.wetterapp.mobile.MainActivity
import de.wetterapp.mobile.R
import de.wetterapp.mobile.domain.Fmt
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.PollenEntry
import de.wetterapp.mobile.domain.WeatherAlert

object Notifier {
    const val CHANNEL_WARNINGS = "warnings"
    const val CHANNEL_POLLEN = "pollen"
    const val EXTRA_ROUTE = "route"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WARNINGS, context.getString(R.string.channel_warnings), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = context.getString(R.string.channel_warnings_desc) },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_POLLEN, context.getString(R.string.channel_pollen), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.channel_pollen_desc) },
        )
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun intent(context: Context, route: String): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ROUTE, route)
        }
        return PendingIntent.getActivity(context, route.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    @Suppress("MissingPermission")
    fun showWarning(context: Context, place: Place, alert: WeatherAlert, tz: String?) {
        if (!canNotify(context)) return
        val until = alert.expires?.let { " bis ${Fmt.dateTimeShort(it, tz)}" } ?: ""
        val n = NotificationCompat.Builder(context, CHANNEL_WARNINGS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${alert.event} – ${place.name}")
            .setContentText(alert.headline + until)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${alert.headline}$until\n\n${alert.description}"))
            .setPriority(if (alert.severity.level >= 3) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(intent(context, "warnings"))
            .setAutoCancel(true)
            .setSubText("Quelle: ${alert.source}")
            .build()
        NotificationManagerCompat.from(context).notify(alert.id.hashCode(), n)
    }

    @Suppress("MissingPermission")
    fun showPollen(context: Context, place: Place, entries: List<PollenEntry>) {
        if (!canNotify(context) || entries.isEmpty()) return
        val text = entries.joinToString(" • ") { "${it.type.label}: ${it.level?.label ?: "–"}" }
        val n = NotificationCompat.Builder(context, CHANNEL_POLLEN)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Pollenflug heute in ${place.name}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(intent(context, "pollen"))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(4711, n)
    }
}
