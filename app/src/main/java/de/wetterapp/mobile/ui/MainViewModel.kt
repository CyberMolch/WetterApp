package de.wetterapp.mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.wetterapp.mobile.AppContainer
import de.wetterapp.mobile.data.repo.DashboardState
import de.wetterapp.mobile.data.repo.LocationResult
import de.wetterapp.mobile.data.update.UpdateState
import de.wetterapp.mobile.domain.AppSettings
import de.wetterapp.mobile.domain.DashboardTile
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.Units
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchState(val query: String = "", val loading: Boolean = false, val results: List<Place> = emptyList(), val error: String? = null)

/** Gemeinsamer, Activity-weiter ViewModel für alle Bildschirme. */
@OptIn(FlowPreview::class)
class MainViewModel(val container: AppContainer) : ViewModel() {
    val dashboard: StateFlow<DashboardState> = container.weather.state
    val settings: StateFlow<AppSettings> = container.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val units: StateFlow<Units> = settings.map { Units.from(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, Units())
    val favorites: StateFlow<List<Place>> = container.places.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val online: StateFlow<Boolean> = container.network.online
    val skiArea: StateFlow<de.wetterapp.mobile.domain.SkiArea?> =
        container.settings.skiArea.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setSkiArea(area: de.wetterapp.mobile.domain.SkiArea?) = viewModelScope.launch {
        container.settings.setSkiArea(area)
        container.weather.refreshSnow()
    }
    val gpsPlace: StateFlow<Place?> = container.places.gpsPlace.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _locationMessage = MutableStateFlow<String?>(null)
    val locationMessage: StateFlow<String?> = _locationMessage.asStateFlow()

    private val _locating = MutableStateFlow(false)
    val locating: StateFlow<Boolean> = _locating.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()
    private val queryFlow = MutableStateFlow("")

    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update: StateFlow<UpdateState> = _update.asStateFlow()
    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            queryFlow.debounce(350).distinctUntilChanged().collectLatest { q ->
                if (q.trim().length < 2) {
                    _search.value = SearchState(query = q)
                    return@collectLatest
                }
                _search.value = _search.value.copy(loading = true, error = null)
                val r = runCatching { container.places.search(q) }
                _search.value = SearchState(
                    query = q,
                    loading = false,
                    results = r.getOrDefault(emptyList()),
                    error = r.exceptionOrNull()?.let { "Suche fehlgeschlagen. Bitte Internetverbindung prüfen." }
                        ?: if (r.getOrNull().isNullOrEmpty()) "Keine Orte gefunden." else null,
                )
            }
        }
        // Beim Start: GPS-Ort auffrischen, sofern er verwendet wird.
        viewModelScope.launch {
            val s = container.settings.current()
            if (s.useDeviceLocation && container.places.hasLocationPermission() &&
                (s.selectedPlaceId == null || s.selectedPlaceId == Place.CURRENT_LOCATION_ID)
            ) {
                locate(select = s.selectedPlaceId == null)
            }
        }
    }

    fun refresh(force: Boolean = true) {
        viewModelScope.launch {
            val s = settings.value
            if (s.useDeviceLocation && dashboard.value.place?.isCurrentLocation == true && container.places.hasLocationPermission()) {
                container.places.refreshDeviceLocation(selectIt = false)
            }
            container.weather.refresh(force)
        }
    }

    fun locate(select: Boolean = true) {
        viewModelScope.launch {
            _locating.value = true
            val result = container.places.refreshDeviceLocation(selectIt = select)
            _locating.value = false
            _locationMessage.value = when (result) {
                is LocationResult.Ok -> null
                LocationResult.NoPermission -> "Keine Standortberechtigung. Du kannst Orte auch manuell suchen."
                LocationResult.Disabled -> "Standortdienste sind ausgeschaltet."
                LocationResult.Unavailable -> "Standort konnte nicht ermittelt werden."
            }
        }
    }

    fun clearLocationMessage() { _locationMessage.value = null }

    fun onQuery(q: String) {
        _search.value = _search.value.copy(query = q)
        queryFlow.value = q
    }

    fun select(place: Place) = viewModelScope.launch { container.places.select(place) }
    fun selectCurrentLocation() = viewModelScope.launch {
        if (gpsPlace.value != null) container.settings.setSelectedPlace(Place.CURRENT_LOCATION_ID)
        locate(select = true)
    }

    fun addFavorite(place: Place) = viewModelScope.launch { container.places.addFavorite(place) }
    fun removeFavorite(id: String) = viewModelScope.launch { container.places.removeFavorite(id) }
    fun move(id: String, delta: Int) = viewModelScope.launch {
        val ids = favorites.value.map { it.id }.toMutableList()
        val i = ids.indexOf(id)
        val j = i + delta
        if (i < 0 || j !in ids.indices) return@launch
        ids.removeAt(i)
        ids.add(j, id)
        container.places.reorder(ids)
    }

    fun setProvider(feature: String, id: ProviderId) = viewModelScope.launch {
        container.settings.setProvider(feature, id)
        container.weather.refresh(force = true)
    }

    fun updateSettings(block: suspend (de.wetterapp.mobile.data.prefs.SettingsRepository) -> Unit) = viewModelScope.launch {
        block(container.settings)
    }

    fun setTile(tile: DashboardTile, visible: Boolean) = viewModelScope.launch { container.settings.setTile(tile, visible) }

    fun moveTile(tile: DashboardTile, delta: Int) = viewModelScope.launch {
        val order = settings.value.tileOrder.toMutableList()
        val i = order.indexOf(tile)
        val j = i + delta
        if (i < 0 || j !in order.indices) return@launch
        order.removeAt(i)
        order.add(j, tile)
        container.settings.setTileOrder(order)
    }

    fun resetTiles() = viewModelScope.launch {
        container.settings.setTileOrder(DashboardTile.defaultOrder)
        DashboardTile.entries.forEach { container.settings.setTile(it, true) }
        container.settings.setSnowMode(de.wetterapp.mobile.domain.TileMode.AUTO)
        container.settings.setSunMode(de.wetterapp.mobile.domain.TileMode.AUTO)
    }

    fun onboardingDone() = viewModelScope.launch { container.settings.setOnboardingDone() }

    fun clearData() = viewModelScope.launch {
        container.weather.clearCache()
        container.settings.clearPersonalData()
    }

    // ---- In-App-Update ----
    fun checkForUpdate() = viewModelScope.launch {
        _update.value = UpdateState.Checking
        _update.value = container.updates.check()
    }

    fun downloadUpdate() {
        val st = _update.value as? UpdateState.Available ?: return
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _update.value = UpdateState.Downloading(st.info, 0f)
            try {
                val file = container.updates.download(st.info) { p -> _update.value = UpdateState.Downloading(st.info, p) }
                _update.value = UpdateState.ReadyToInstall(st.info, file)
                installUpdate()
            } catch (e: Exception) {
                _update.value = UpdateState.Failed(e.message ?: "Download fehlgeschlagen.")
            }
        }
    }

    fun installUpdate() {
        val st = _update.value as? UpdateState.ReadyToInstall ?: return
        if (!container.updates.canInstall()) {
            container.updates.openInstallPermissionSettings()
            return
        }
        runCatching { container.updates.install(st.file) }
            .onFailure { _update.value = UpdateState.Failed("Installer konnte nicht geöffnet werden.") }
    }
}
