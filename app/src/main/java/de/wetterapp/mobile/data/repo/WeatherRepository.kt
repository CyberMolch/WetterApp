package de.wetterapp.mobile.data.repo

import de.wetterapp.mobile.data.local.CacheDao
import de.wetterapp.mobile.data.local.CacheEntity
import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.net.userMessage
import de.wetterapp.mobile.data.prefs.SettingsRepository
import de.wetterapp.mobile.domain.AirQualityData
import de.wetterapp.mobile.domain.AlertsData
import de.wetterapp.mobile.domain.AppSettings
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.GroundData
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.PollenData
import de.wetterapp.mobile.domain.RadarTimeline
import de.wetterapp.mobile.domain.SkiArea
import de.wetterapp.mobile.domain.SnowData
import de.wetterapp.mobile.domain.WeatherData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer

/** Zustand eines Datenbereichs inkl. Herkunft und Aktualität. */
data class Section<T>(
    val data: T? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val fromCache: Boolean = false,
    val fetchedAt: Long? = null,
    val unsupported: Boolean = false,
) {
    /** Daten älter als [maxAgeMs] gelten als veraltet und werden markiert. */
    fun isStale(maxAgeMs: Long, now: Long = System.currentTimeMillis()): Boolean =
        fetchedAt != null && now - fetchedAt > maxAgeMs
}

data class DashboardState(
    val place: Place? = null,
    val weather: Section<WeatherData> = Section(),
    val air: Section<AirQualityData> = Section(),
    val pollen: Section<PollenData> = Section(),
    val alerts: Section<AlertsData> = Section(),
    val snow: Section<SnowData> = Section(),
    val ground: Section<GroundData> = Section(),
    val refreshing: Boolean = false,
    val lastRefreshAttempt: Long? = null,
)

class WeatherRepository(
    private val registry: ProviderRegistry,
    private val cache: CacheDao,
    private val settings: SettingsRepository,
    private val appScope: CoroutineScope,
) {
    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()
    private val mutex = Mutex()

    companion object {
        const val MIN = 60_000L
        const val STALE_WEATHER = 3 * 60 * MIN
    }

    /** Wechselt den Ort: zeigt sofort Cache-Daten, lädt dann im Hintergrund nach. */
    fun setPlace(place: Place?) {
        val current = _state.value.place
        if (place == null) {
            _state.value = DashboardState()
            return
        }
        val samePlace = current != null && current.id == place.id &&
            Geo.distanceKm(current.lat, current.lon, place.lat, place.lon) < 0.5
        if (samePlace) {
            _state.update { it.copy(place = place) }
            return
        }
        _state.value = DashboardState(place = place)
        appScope.launch {
            loadFromCacheOnly(place)
            refresh(force = false)
        }
    }

    private suspend fun loadFromCacheOnly(place: Place) {
        val s = settings.current()
        val key = Geo.cacheKey(place.lat, place.lon)
        val w = readCache("weather:${s.weatherProvider}:$key", WeatherData.serializer())
        val a = readCache("air:$key", AirQualityData.serializer())
        val p = readCache("pollen:${s.pollenProvider}:$key", PollenData.serializer())
        val al = readCache("alerts:$key", AlertsData.serializer())
        val sn = readCache("snow:$key", SnowData.serializer())
        val gr = readCache("ground:$key", GroundData.serializer())
        _state.update { st ->
            if (st.place?.id != place.id) st else st.copy(
                weather = if (st.weather.data == null && w != null) Section(w.first, fromCache = true, fetchedAt = w.second) else st.weather,
                air = if (st.air.data == null && a != null) Section(a.first, fromCache = true, fetchedAt = a.second) else st.air,
                pollen = if (st.pollen.data == null && p != null) Section(p.first, fromCache = true, fetchedAt = p.second) else st.pollen,
                alerts = if (st.alerts.data == null && al != null) Section(al.first, fromCache = true, fetchedAt = al.second) else st.alerts,
                snow = if (st.snow.data == null && sn != null) Section(sn.first, fromCache = true, fetchedAt = sn.second) else st.snow,
                ground = if (st.ground.data == null && gr != null) Section(gr.first, fromCache = true, fetchedAt = gr.second) else st.ground,
            )
        }
    }

    /** Lädt alle Bereiche parallel. [force] ignoriert die Mindestabstände zwischen Abrufen. */
    suspend fun refresh(force: Boolean) {
        val place = _state.value.place ?: return
        mutex.withLock {
            val s = settings.current()
            _state.update {
                it.copy(
                    refreshing = true, lastRefreshAttempt = System.currentTimeMillis(),
                    weather = it.weather.copy(loading = true), air = it.air.copy(loading = true),
                    pollen = it.pollen.copy(loading = true), alerts = it.alerts.copy(loading = true),
                    snow = it.snow.copy(loading = true), ground = it.ground.copy(loading = true),
                )
            }
            coroutineScope {
                val w = async { loadWeather(place, s, force) }
                val a = async { loadAir(place, force) }
                val p = async { loadPollen(place, s, force) }
                val al = async { loadAlerts(place, s, force) }
                val sn = async { loadSnow(place, force) }
                val gr = async { loadGround(place, force) }
                val results = listOf(w, a, p, al, sn, gr)
                results.forEach { it.await() }
            }
            _state.update { it.copy(refreshing = false) }
        }
    }

    private fun <T> merge(old: Section<T>, result: LoadResult<T>): Section<T> = when (result) {
        is LoadResult.Ok -> Section(result.data, fromCache = result.fromCache, fetchedAt = result.fetchedAt)
        is LoadResult.Failed -> old.copy(loading = false, error = result.message, data = old.data ?: result.cached,
            fetchedAt = old.fetchedAt ?: result.cachedAt, fromCache = true)
        is LoadResult.Unsupported -> Section(unsupported = true, error = result.message)
    }

    private suspend fun loadWeather(place: Place, s: AppSettings, force: Boolean) {
        val key = "weather:${s.weatherProvider}:${Geo.cacheKey(place.lat, place.lon)}"
        val maxAge = (s.refreshMinutes.coerceAtLeast(15)) * MIN
        val result = cached(key, WeatherData.serializer(), if (force) 2 * MIN else maxAge) {
            var lastError: Throwable? = null
            for (provider in registry.weatherChain(s, place)) {
                try {
                    return@cached provider.fetch(place)
                } catch (e: Throwable) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    android.util.Log.w("WetterApp", "Wetteranbieter ${provider.name} fehlgeschlagen: ${e.message}")
                    lastError = e
                }
            }
            throw lastError ?: IllegalStateException("Kein Wetteranbieter verfügbar")
        }
        _state.update { if (it.place?.id == place.id) it.copy(weather = merge(it.weather, result)) else it }
    }

    private suspend fun loadAir(place: Place, force: Boolean) {
        val key = "air:${Geo.cacheKey(place.lat, place.lon)}"
        val result = cached(key, AirQualityData.serializer(), if (force) 10 * MIN else 60 * MIN) {
            registry.airQuality.fetch(place)
        }
        _state.update { if (it.place?.id == place.id) it.copy(air = merge(it.air, result)) else it }
    }

    private suspend fun loadPollen(place: Place, s: AppSettings, force: Boolean) {
        val chain = registry.pollenChain(s, place)
        val result: LoadResult<PollenData> = if (chain.isEmpty()) {
            LoadResult.Unsupported("Für diesen Ort ist keine kostenlose Pollenvorhersage verfügbar.")
        } else {
            val key = "pollen:${s.pollenProvider}:${Geo.cacheKey(place.lat, place.lon)}"
            cached(key, PollenData.serializer(), if (force) 30 * MIN else 3 * 60 * MIN) {
                var lastError: Throwable? = null
                for (provider in chain) {
                    try {
                        val data = provider.fetch(place)
                        if (data.days.isNotEmpty()) return@cached data
                    } catch (e: Throwable) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        lastError = e
                    }
                }
                throw lastError ?: IllegalStateException("Derzeit keine Pollendaten verfügbar (außerhalb der Saison?).")
            }
        }
        _state.update { if (it.place?.id == place.id) it.copy(pollen = merge(it.pollen, result)) else it }
    }

    private suspend fun loadAlerts(place: Place, s: AppSettings, force: Boolean) {
        val chain = registry.warningChain(s, place)
        val result: LoadResult<AlertsData> = if (chain.isEmpty()) {
            LoadResult.Unsupported("Amtliche Warnungen sind derzeit nur für Deutschland (DWD) integriert.")
        } else {
            val key = "alerts:${Geo.cacheKey(place.lat, place.lon)}"
            cached(key, AlertsData.serializer(), 10 * MIN) { chain.first().fetch(place) }
        }
        _state.update { if (it.place?.id == place.id) it.copy(alerts = merge(it.alerts, result)) else it }
    }

    private suspend fun loadSnow(place: Place, force: Boolean) {
        val ski = settings.skiArea.first()
        val key = "snow:${Geo.cacheKey(place.lat, place.lon)}:${ski?.id ?: "auto"}"
        val result = cached(key, SnowData.serializer(), if (force) 30 * MIN else 3 * 60 * MIN) {
            registry.snow.fetch(place, ski)
        }
        _state.update { if (it.place?.id == place.id) it.copy(snow = merge(it.snow, result)) else it }
    }

    private suspend fun loadGround(place: Place, force: Boolean) {
        val key = "ground:${Geo.cacheKey(place.lat, place.lon)}"
        val result = cached(key, GroundData.serializer(), if (force) 10 * MIN else 30 * MIN) {
            registry.ground.fetch(place)
        }
        _state.update { if (it.place?.id == place.id) it.copy(ground = merge(it.ground, result)) else it }
    }

    // ---------------------------------------------------------------------------------
    // Radar & Skigebiete werden nicht im Dashboard-Zustand gehalten.
    suspend fun radarTimeline(lat: Double, lon: Double): Result<RadarTimeline> {
        val s = settings.current()
        var last: Throwable? = null
        for (p in registry.radarChain(s, lat, lon)) {
            try {
                return Result.success(p.timeline())
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("WetterApp", "Radaranbieter ${p.id} fehlgeschlagen: ${e.message}")
                last = e
            }
        }
        return Result.failure(last ?: IllegalStateException("Kein Radaranbieter verfügbar"))
    }

    suspend fun skiAreas(place: Place): Result<List<SkiArea>> {
        val key = "ski:${Geo.cacheKey(place.lat, place.lon)}"
        return when (val r = cached(key, kotlinx.serialization.builtins.ListSerializer(SkiArea.serializer()), 7 * 24 * 60 * MIN) {
            registry.snow.skiAreas(place.lat, place.lon)
        }) {
            is LoadResult.Ok -> Result.success(r.data)
            is LoadResult.Failed -> r.cached?.let { Result.success(it) } ?: Result.failure(Exception(r.message))
            is LoadResult.Unsupported -> Result.failure(Exception(r.message))
        }
    }

    /** Nach Änderung des Skigebiets nur den Schneebereich neu laden. */
    suspend fun refreshSnow() {
        val place = _state.value.place ?: return
        _state.update { it.copy(snow = it.snow.copy(loading = true)) }
        loadSnow(place, force = true)
    }

    suspend fun searchSkiAreas(query: String): Result<List<SkiArea>> = try {
        Result.success(registry.snow.searchSkiAreas(query, _state.value.place))
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
        Result.failure(Exception(e.userMessage()))
    }

    suspend fun snowAt(area: SkiArea): Result<SnowData> {
        val key = "snowarea:${area.id}"
        return when (val r = cached(key, SnowData.serializer(), 3 * 60 * MIN) { registry.snow.snowAt(area.lat, area.lon, area.name) }) {
            is LoadResult.Ok -> Result.success(r.data)
            is LoadResult.Failed -> r.cached?.let { Result.success(it) } ?: Result.failure(Exception(r.message))
            is LoadResult.Unsupported -> Result.failure(Exception(r.message))
        }
    }

    /** Wetter für einen beliebigen Ort (z. B. Hintergrundprüfung), ohne den UI-Zustand zu ändern. */
    suspend fun alertsFor(place: Place): AlertsData? {
        val s = settings.current()
        val chain = registry.warningChain(s, place)
        if (chain.isEmpty()) return null
        val key = "alerts:${Geo.cacheKey(place.lat, place.lon)}"
        return when (val r = cached(key, AlertsData.serializer(), 10 * MIN) { chain.first().fetch(place) }) {
            is LoadResult.Ok -> r.data
            else -> null
        }
    }

    suspend fun pollenFor(place: Place): PollenData? {
        val s = settings.current()
        val chain = registry.pollenChain(s, place)
        if (chain.isEmpty()) return null
        val key = "pollen:${s.pollenProvider}:${Geo.cacheKey(place.lat, place.lon)}"
        return when (val r = cached(key, PollenData.serializer(), 3 * 60 * MIN) { chain.first().fetch(place) }) {
            is LoadResult.Ok -> r.data
            is LoadResult.Failed -> r.cached
            else -> null
        }
    }

    suspend fun clearCache() = cache.clear()

    suspend fun pruneCache() = cache.prune(System.currentTimeMillis() - 14L * 24 * 60 * MIN)

    // ---------------------------------------------------------------------------------

    sealed interface LoadResult<out T> {
        data class Ok<T>(val data: T, val fromCache: Boolean, val fetchedAt: Long) : LoadResult<T>
        data class Failed<T>(val message: String, val cached: T?, val cachedAt: Long?) : LoadResult<T>
        data class Unsupported(val message: String) : LoadResult<Nothing>
    }

    private suspend fun <T> readCache(key: String, serializer: KSerializer<T>): Pair<T, Long>? {
        val entry = runCatching { cache.get(key) }.getOrNull() ?: return null
        val data = runCatching { Http.json.decodeFromString(serializer, entry.payload) }.getOrNull() ?: return null
        return data to entry.fetchedAt
    }

    private suspend fun <T> cached(
        key: String,
        serializer: KSerializer<T>,
        maxAgeMs: Long,
        fetch: suspend () -> T,
    ): LoadResult<T> {
        val existing = readCache(key, serializer)
        val now = System.currentTimeMillis()
        if (existing != null && now - existing.second < maxAgeMs) {
            return LoadResult.Ok(existing.first, fromCache = true, fetchedAt = existing.second)
        }
        return try {
            val data = fetch()
            runCatching {
                cache.put(CacheEntity(key, Http.json.encodeToString(serializer, data), now, null, null, null))
            }
            LoadResult.Ok(data, fromCache = false, fetchedAt = now)
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("WetterApp", "Laden fehlgeschlagen ($key): ${e.javaClass.simpleName}: ${e.message}")
            LoadResult.Failed(e.userMessage(), existing?.first, existing?.second)
        }
    }
}
