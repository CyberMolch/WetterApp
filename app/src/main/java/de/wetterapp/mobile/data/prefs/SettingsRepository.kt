package de.wetterapp.mobile.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.domain.AppSettings
import de.wetterapp.mobile.domain.DashboardTile
import de.wetterapp.mobile.domain.MapStyle
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.PrecipUnit
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.SnowUnit
import de.wetterapp.mobile.domain.TempUnit
import de.wetterapp.mobile.domain.TileMode
import de.wetterapp.mobile.domain.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val weather = stringPreferencesKey("provider_weather")
        val radar = stringPreferencesKey("provider_radar")
        val pollen = stringPreferencesKey("provider_pollen")
        val warnings = stringPreferencesKey("provider_warnings")
        val fallback = booleanPreferencesKey("auto_fallback")
        val refresh = intPreferencesKey("refresh_minutes")
        val warnNotify = booleanPreferencesKey("notify_warnings")
        val warnLevel = intPreferencesKey("notify_warning_level")
        val pollenNotify = booleanPreferencesKey("notify_pollen")
        val pollenThreshold = intPreferencesKey("notify_pollen_threshold")
        val temp = stringPreferencesKey("unit_temp")
        val wind = stringPreferencesKey("unit_wind")
        val precip = stringPreferencesKey("unit_precip")
        val snow = stringPreferencesKey("unit_snow")
        val tiles = stringSetPreferencesKey("dashboard_tiles")
        val useGps = booleanPreferencesKey("use_device_location")
        val mapStyle = stringPreferencesKey("map_style")
        val selected = stringPreferencesKey("selected_place")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val gpsPlace = stringPreferencesKey("gps_place_json")
        val notifiedAlerts = stringSetPreferencesKey("notified_alert_ids")
        val pollenNotifiedDay = stringPreferencesKey("pollen_notified_day")
        val animations = booleanPreferencesKey("animations")
        val tileOrder = stringPreferencesKey("dashboard_tile_order_v2") // v2: neue Standardreihenfolge mit dem Design 1.0b
        val snowMode = stringPreferencesKey("tile_snow_mode")
        val sunMode = stringPreferencesKey("tile_sun_mode")
        val skiArea = stringPreferencesKey("ski_area_json")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            weatherProvider = ProviderId.parse(p[K.weather], ProviderId.AUTO),
            radarProvider = ProviderId.parse(p[K.radar], ProviderId.AUTO),
            pollenProvider = ProviderId.parse(p[K.pollen], ProviderId.AUTO),
            warningProvider = ProviderId.parse(p[K.warnings], ProviderId.AUTO),
            autoFallback = p[K.fallback] ?: true,
            refreshMinutes = p[K.refresh] ?: 60,
            warningNotifications = p[K.warnNotify] ?: false,
            warningMinLevel = p[K.warnLevel] ?: 2,
            pollenNotifications = p[K.pollenNotify] ?: false,
            pollenThreshold = p[K.pollenThreshold] ?: 4,
            tempUnit = enumOr(p[K.temp], TempUnit.CELSIUS),
            windUnit = enumOr(p[K.wind], WindUnit.KMH),
            precipUnit = enumOr(p[K.precip], PrecipUnit.MM),
            snowUnit = enumOr(p[K.snow], SnowUnit.CM),
            tiles = p[K.tiles]?.let { DashboardTile.parseList(it.toList()).toSet() } ?: DashboardTile.entries.toSet(),
            tileOrder = p[K.tileOrder]?.split(',')?.let { saved ->
                val list = DashboardTile.parseList(saved)
                list + DashboardTile.defaultOrder.filter { it !in list } // neue Kacheln hinten anfügen
            } ?: DashboardTile.defaultOrder,
            snowMode = enumOr(p[K.snowMode], TileMode.AUTO),
            sunMode = enumOr(p[K.sunMode], TileMode.AUTO),
            useDeviceLocation = p[K.useGps] ?: true,
            mapStyle = enumOr(p[K.mapStyle], MapStyle.STANDARD),
            selectedPlaceId = p[K.selected],
            onboardingDone = p[K.onboarding] ?: false,
            animations = p[K.animations] ?: true,
        )
    }

    val skiArea: Flow<de.wetterapp.mobile.domain.SkiArea?> = context.dataStore.data.map { p ->
        p[K.skiArea]?.let { runCatching { Http.json.decodeFromString(de.wetterapp.mobile.domain.SkiArea.serializer(), it) }.getOrNull() }
    }

    suspend fun setSkiArea(area: de.wetterapp.mobile.domain.SkiArea?) = context.dataStore.edit {
        if (area == null) it.remove(K.skiArea) else it[K.skiArea] = Http.json.encodeToString(de.wetterapp.mobile.domain.SkiArea.serializer(), area)
    }

    val gpsPlace: Flow<Place?> = context.dataStore.data.map { p ->
        p[K.gpsPlace]?.let { runCatching { Http.json.decodeFromString(Place.serializer(), it) }.getOrNull() }
    }

    suspend fun current(): AppSettings = settings.first()

    private inline fun <reified E : Enum<E>> enumOr(s: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == s } ?: default

    suspend fun setProvider(feature: String, id: ProviderId) = context.dataStore.edit {
        val key = when (feature) {
            "radar" -> K.radar
            "pollen" -> K.pollen
            "warnings" -> K.warnings
            else -> K.weather
        }
        it[key] = id.name
    }

    suspend fun setAutoFallback(v: Boolean) = context.dataStore.edit { it[K.fallback] = v }
    suspend fun setRefreshMinutes(v: Int) = context.dataStore.edit { it[K.refresh] = v }
    suspend fun setWarningNotifications(v: Boolean) = context.dataStore.edit { it[K.warnNotify] = v }
    suspend fun setWarningMinLevel(v: Int) = context.dataStore.edit { it[K.warnLevel] = v }
    suspend fun setPollenNotifications(v: Boolean) = context.dataStore.edit { it[K.pollenNotify] = v }
    suspend fun setPollenThreshold(v: Int) = context.dataStore.edit { it[K.pollenThreshold] = v }
    suspend fun setTempUnit(v: TempUnit) = context.dataStore.edit { it[K.temp] = v.name }
    suspend fun setWindUnit(v: WindUnit) = context.dataStore.edit { it[K.wind] = v.name }
    suspend fun setPrecipUnit(v: PrecipUnit) = context.dataStore.edit { it[K.precip] = v.name }
    suspend fun setSnowUnit(v: SnowUnit) = context.dataStore.edit { it[K.snow] = v.name }
    suspend fun setUseDeviceLocation(v: Boolean) = context.dataStore.edit { it[K.useGps] = v }
    suspend fun setMapStyle(v: MapStyle) = context.dataStore.edit { it[K.mapStyle] = v.name }
    suspend fun setAnimations(v: Boolean) = context.dataStore.edit { it[K.animations] = v }
    suspend fun setOnboardingDone() = context.dataStore.edit { it[K.onboarding] = true }

    suspend fun setTile(tile: DashboardTile, visible: Boolean) = context.dataStore.edit { p ->
        val currentSet = (p[K.tiles]?.let { DashboardTile.parseList(it.toList()) } ?: DashboardTile.entries).map { it.name }.toSet()
        p[K.tiles] = if (visible) currentSet + tile.name else currentSet - tile.name
    }

    suspend fun setTileOrder(order: List<DashboardTile>) = context.dataStore.edit { it[K.tileOrder] = order.joinToString(",") { t -> t.name } }
    suspend fun setSnowMode(m: TileMode) = context.dataStore.edit { it[K.snowMode] = m.name }
    suspend fun setSunMode(m: TileMode) = context.dataStore.edit { it[K.sunMode] = m.name }

    suspend fun setSelectedPlace(id: String?) = context.dataStore.edit {
        if (id == null) it.remove(K.selected) else it[K.selected] = id
    }

    suspend fun setGpsPlace(place: Place) = context.dataStore.edit {
        it[K.gpsPlace] = Http.json.encodeToString(Place.serializer(), place)
    }

    suspend fun notifiedAlertIds(): Set<String> = context.dataStore.data.first()[K.notifiedAlerts] ?: emptySet()
    suspend fun setNotifiedAlertIds(ids: Set<String>) = context.dataStore.edit { it[K.notifiedAlerts] = ids.toList().takeLast(200).toSet() }
    suspend fun pollenNotifiedDay(): String? = context.dataStore.data.first()[K.pollenNotifiedDay]
    suspend fun setPollenNotifiedDay(day: String) = context.dataStore.edit { it[K.pollenNotifiedDay] = day }

    suspend fun clearPersonalData() = context.dataStore.edit {
        it.remove(K.gpsPlace)
        it.remove(K.selected)
        it.remove(K.notifiedAlerts)
    }
}
