package de.wetterapp.mobile.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import de.wetterapp.mobile.domain.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/**
 * Standortbestimmung ausschließlich über das Android-System (LocationManager) –
 * ohne Google-Play-Dienste und ohne Weitergabe an Dritte. Ortsname per Android-Geocoder.
 */
class LocationService(private val context: Context) {
    private val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val executor = Executors.newSingleThreadExecutor()

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isPrecise(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean = LocationManagerCompat.isLocationEnabled(lm)

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): Location? {
        if (!hasPermission()) return null
        val providers = buildList {
            if (isPrecise() && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                add(0, LocationManager.FUSED_PROVIDER)
            }
        }
        val lastKnown = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        // Ein frischer letzter Standort (< 10 Min.) genügt für Wetterdaten und schont den Akku.
        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 10 * 60_000) return lastKnown
        for (provider in providers) {
            val fresh = withTimeoutOrNull(12_000) { requestSingle(provider) }
            if (fresh != null) return fresh
        }
        return lastKnown
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingle(provider: String): Location? = suspendCancellableCoroutine { cont ->
        val signal = CancellationSignal()
        cont.invokeOnCancellation { signal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(lm, provider, signal, executor) { loc ->
                if (cont.isActive) cont.resume(loc)
            }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    /** Ortsname für Koordinaten. Fällt bei fehlendem Geocoder auf Koordinaten zurück. */
    suspend fun reverseGeocode(lat: Double, lon: Double): Place {
        val address = withContext(Dispatchers.IO) { runCatching { geocode(lat, lon) }.getOrNull() }
        val name = address?.locality ?: address?.subAdminArea ?: address?.featureName
            ?: String.format(Locale.GERMANY, "%.3f°, %.3f°", lat, lon)
        return Place(
            id = Place.CURRENT_LOCATION_ID,
            name = name,
            region = address?.adminArea,
            country = address?.countryName,
            countryCode = address?.countryCode,
            lat = lat,
            lon = lon,
            postcode = address?.postalCode,
            isCurrentLocation = true,
            district = address?.subAdminArea?.takeIf { it != name },
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun geocode(lat: Double, lon: Double): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.GERMANY)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    })
                }
            }
        } else {
            geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
        }
    }
}
