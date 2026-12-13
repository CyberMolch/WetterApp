package de.wetterapp.mobile.ui.radar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Gravity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.WetterApp
import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.domain.Feature
import de.wetterapp.mobile.domain.Fmt
import de.wetterapp.mobile.domain.MapStyle
import de.wetterapp.mobile.domain.ProviderOptions
import de.wetterapp.mobile.domain.RadarTimeline
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.AutoText
import de.wetterapp.mobile.ui.components.ChoiceDialog
import de.wetterapp.mobile.ui.components.IconCircleButton
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WDims
import de.wetterapp.mobile.ui.theme.WType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Point
import kotlin.coroutines.resume

private const val RADAR_OPACITY = 0.78f

@Composable
fun RadarScreen(vm: MainViewModel, fullscreen: Boolean, onToggleFullscreen: () -> Unit) {
    val dashboard by vm.dashboard.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val place = dashboard.place
    val lat = place?.lat ?: 51.16
    val lon = place?.lon ?: 10.45

    var timeline by remember { mutableStateOf<RadarTimeline?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var frameIndex by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var showProvider by remember { mutableStateOf(false) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var layersFor by remember { mutableStateOf<Pair<Style, Long>?>(null) }

    LaunchedEffect(lat, lon, settings.radarProvider, reload) {
        error = null
        val r = vm.container.weather.radarTimeline(lat, lon)
        r.onSuccess { t ->
            timeline = t
            frameIndex = t.frames.indexOfLast { !it.isForecast }.coerceAtLeast(0)
        }.onFailure { error = "Radar derzeit nicht verfügbar: ${it.message ?: "unbekannter Fehler"}" }
    }
    // Automatische Aktualisierung alle 5 Minuten (neue Radarbilder).
    LaunchedEffect(Unit) {
        while (true) {
            delay(5 * 60_000L)
            if (!playing) reload++
        }
    }
    // Animation
    LaunchedEffect(playing, timeline) {
        val t = timeline ?: return@LaunchedEffect
        while (playing && t.frames.isNotEmpty()) {
            delay(if (frameIndex == t.frames.lastIndex) 1500 else 650)
            frameIndex = (frameIndex + 1) % t.frames.size
        }
    }

    // Radar-Ebenen einfügen, sobald Stil und Zeitleiste bereit sind.
    LaunchedEffect(style, timeline) {
        val s = style ?: return@LaunchedEffect
        val t = timeline ?: return@LaunchedEffect
        if (layersFor?.first === s && layersFor?.second == t.fetchedAt) return@LaunchedEffect
        installRadarLayers(s, t, frameIndex)
        installLocation(s, lat, lon)
        layersFor = s to t.fetchedAt
    }
    LaunchedEffect(frameIndex, layersFor) {
        val s = style ?: return@LaunchedEffect
        val t = timeline ?: return@LaunchedEffect
        t.frames.indices.forEach { i ->
            s.getLayer("radar-layer-$i")?.setProperties(PropertyFactory.rasterOpacity(if (i == frameIndex) RADAR_OPACITY else 0f))
        }
    }

    Box(Modifier.fillMaxSize().background(WColors.BgBottom)) {
        MapLibreView(
            styleUrl = settings.mapStyle.url,
            lat = lat, lon = lon,
            onMap = { map = it },
            onStyle = { style = it },
            modifier = Modifier.fillMaxSize(),
        )

        // Abdunklung hinter der Statusleiste, damit Uhrzeit/Symbole lesbar bleiben
        Box(
            Modifier.fillMaxWidth().height(110.dp)
                .background(Brush.verticalGradient(listOf(Color(0xCC0B1325), Color(0x000B1325)))),
        )
        // Kopfzeile
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0xE6142236))
                    .border(1.dp, WColors.CardBorderSoft, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                AutoText("Wetterradar • ${place?.name ?: "Deutschland"}", WType.Title.copy(fontSize = 15.sp), minSize = 11.sp)
                AutoText(timeline?.let { "${it.productLabel} • ${it.providerName}" } ?: "Lade Radar …", WType.Caption, minSize = 8.sp)
            }
            Spacer(Modifier.width(6.dp))
            MapButton(AppIcons.Layers, "Kartenebenen") { showLayers = true }
            Spacer(Modifier.width(6.dp))
            MapButton(if (fullscreen) AppIcons.FullscreenExit else AppIcons.Fullscreen, if (fullscreen) "Vollbild beenden" else "Vollbild", onClick = onToggleFullscreen)
        }

        // Rechte Steuerung
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MapButton(AppIcons.Plus, "Hineinzoomen") { map?.animateCamera(CameraUpdateFactory.zoomIn()) }
            MapButton(AppIcons.Close, "Herauszoomen", rotate = true) { map?.animateCamera(CameraUpdateFactory.zoomOut()) }
            MapButton(AppIcons.MyLocation, "Auf Standort zentrieren") {
                map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), 7.5), 600)
            }
        }

        // Untere Leiste: Zeitleiste, Wiedergabe, Legende
        val t = timeline
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .then(if (fullscreen) Modifier.navigationBarsPadding() else Modifier.navigationBarsPadding().padding(bottom = WDims.NavHeight + 8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color(0xEB142236))
                .border(1.dp, WColors.CardBorderSoft, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (error != null && t == null) {
                Text(error!!, style = WType.Body)
                Text("Tippen zum Wiederholen", style = WType.Link, modifier = Modifier.clickable { reload++ }.padding(top = 4.dp))
            } else if (t == null) {
                Text("Radarbilder werden geladen …", style = WType.Body)
            } else {
                val frame = t.frames.getOrNull(frameIndex)
                val lastPast = t.frames.lastOrNull { !it.isForecast }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(WColors.Accent).clickable { playing = !playing },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (playing) AppIcons.Pause else AppIcons.Play, if (playing) "Pause" else "Wiedergabe", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            (frame?.let { Fmt.time(it.time, null) + " Uhr" } ?: "–") + if (frame?.isForecast == true) "  •  Vorhersage" else "  •  Radar",
                            style = WType.RowBold.copy(color = if (frame?.isForecast == true) WColors.Sun else WColors.TextPrimary),
                        )
                        Text("Letzte Radaraufnahme: ${Fmt.time(lastPast?.time, null)} Uhr", style = WType.Caption)
                    }
                }
                if (t.frames.size > 1) {
                    Slider(
                        value = frameIndex.toFloat(),
                        onValueChange = { playing = false; frameIndex = kotlin.math.round(it).toInt().coerceIn(0, t.frames.lastIndex) },
                        valueRange = 0f..t.frames.lastIndex.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = WColors.AccentLight, activeTrackColor = WColors.Accent, inactiveTrackColor = WColors.Track),
                    )
                    Row(Modifier.fillMaxWidth()) {
                        Text(Fmt.time(t.frames.first().time, null), style = WType.Caption)
                        Spacer(Modifier.weight(1f))
                        if (t.frames.any { it.isForecast }) Text("Jetzt ▸ Vorhersage", style = WType.Caption.copy(color = WColors.Sun))
                        Spacer(Modifier.weight(1f))
                        Text(Fmt.time(t.frames.last().time, null), style = WType.Caption)
                    }
                }
                Spacer(Modifier.height(6.dp))
                RadarLegend(t)
                Spacer(Modifier.height(4.dp))
                Text("Karte: © OpenFreeMap © OpenMapTiles, Daten © OpenStreetMap-Mitwirkende • ${t.attribution}", style = WType.Caption.copy(fontSize = 9.sp))
            }
        }
    }

    if (showLayers) {
        LayerDialog(
            current = settings.mapStyle,
            onStyle = { s -> vm.updateSettings { it.setMapStyle(s) } },
            providerLabel = settings.radarProvider.displayName,
            onProvider = { showLayers = false; showProvider = true },
            onDismiss = { showLayers = false },
        )
    }
    if (showProvider) {
        ChoiceDialog(
            title = "Radarquelle",
            options = ProviderOptions.radar,
            selected = settings.radarProvider,
            label = { it.displayName },
            description = { ProviderOptions.description(it, Feature.RADAR) },
            onSelect = { vm.setProvider("radar", it) },
            onDismiss = { showProvider = false },
        )
    }
}

@Composable
private fun LayerDialog(current: MapStyle, onStyle: (MapStyle) -> Unit, providerLabel: String, onProvider: () -> Unit, onDismiss: () -> Unit) {
    ChoiceDialog(
        title = "Kartenebene",
        options = MapStyle.entries.toList() + listOf<MapStyle?>(null),
        selected = current,
        label = { it?.label ?: "Radarquelle: $providerLabel …" },
        description = { if (it == null) "DWD-Radar oder RainViewer (Schnee getrennt)" else null },
        onSelect = { if (it == null) onProvider() else onStyle(it) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun MapButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, rotate: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color(0xE6142236)).border(1.dp, WColors.CardBorderSoft, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (rotate) {
            // Minus-Symbol aus horizontaler Linie
            Box(Modifier.width(16.dp).height(2.dp).background(Color.White))
        } else {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Farblegende: kompakte Leiste (Regen/Schnee leicht → stark). Für das DWD-Radar kann zusätzlich
 * die offizielle Legende des WMS-Dienstes (mm/h-Klassen) eingeblendet werden.
 */
@Composable
private fun RadarLegend(t: RadarTimeline) {
    val context = LocalContext.current
    var showOfficial by remember { mutableStateOf(false) }
    val legend by produceState<ImageBitmap?>(null, t.legendUrl) {
        val url = t.legendUrl ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = Http.getBytes(Http.client(context), url)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val rain = if (t.supportsSnow) listOf(Color(0xFF9BE1F2), Color(0xFF3F8BE8), Color(0xFF2E5FD0), Color(0xFFF2D338), Color(0xFFF0862E), Color(0xFFE53636), Color(0xFFC23BCB))
    else listOf(Color(0xFFB4F0F0), Color(0xFF52D2E6), Color(0xFF1E8CDC), Color(0xFF1E46B4), Color(0xFFF0E61E), Color(0xFFF0961E), Color(0xFFE11E1E), Color(0xFFB41EB4))
    val snow = listOf(Color(0xFFE9F6FF), Color(0xFFB7E0FF), Color(0xFF7FC2F5))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (t.supportsSnow) "Regen" else "mm/h", style = WType.Caption, modifier = Modifier.width(44.dp))
        GradientBar(rain, Modifier.weight(1f))
    }
    if (t.supportsSnow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Schnee", style = WType.Caption, modifier = Modifier.width(44.dp))
            GradientBar(snow, Modifier.weight(1f))
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (t.supportsSnow) "leicht" else "0,1", style = WType.Caption)
        Spacer(Modifier.weight(1f))
        if (legend != null) {
            Text(
                "Offizielle Legende", style = WType.Link,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { showOfficial = true }.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.weight(1f))
        }
        Text(if (t.supportsSnow) "stark" else "> 100", style = WType.Caption)
    }
    if (showOfficial && legend != null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showOfficial = false }) {
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF182537)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("DWD-Niederschlagsradar (mm/h)", style = WType.Title)
                Spacer(Modifier.height(8.dp))
                Image(legend!!, "Offizielle Farblegende des DWD", contentScale = ContentScale.Fit, modifier = Modifier.heightIn(max = 420.dp))
                Text("Quelle: Deutscher Wetterdienst (WMS GetLegendGraphic)", style = WType.Caption)
            }
        }
    }
}

@Composable
private fun GradientBar(colors: List<Color>, modifier: Modifier) {
    Canvas(modifier.height(8.dp)) {
        drawRoundRect(Brush.horizontalGradient(colors), Offset.Zero, Size(size.width, size.height), CornerRadius(size.height / 2))
    }
}

// ------------------------------------------------------------------------------------------------
// MapLibre-Integration
// ------------------------------------------------------------------------------------------------

@Composable
private fun MapLibreView(
    styleUrl: String,
    lat: Double,
    lon: Double,
    onMap: (MapLibreMap) -> Unit,
    onStyle: (Style) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    zoom: Double = 6.6,
    fallbackStyleUrl: String? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val density = LocalDensity.current
    // TextureView-Modus für die Vorschau: verhält sich in scrollenden Listen zuverlässig.
    val mapView = remember {
        val options = MapLibreMapOptions.createFromAttributes(context).textureMode(!interactive)
        MapView(context, options).apply { onCreate(null) }
    }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedUrl by remember { mutableStateOf<String?>(null) }
    // Lädt ein Kartenstil nicht (z. B. Server ändert Stile), wird auf den Ersatzstil gewechselt.
    var useFallback by remember { mutableStateOf(false) }
    DisposableEffect(mapView, fallbackStyleUrl) {
        val listener = MapView.OnDidFailLoadingMapListener { if (fallbackStyleUrl != null) useFallback = true }
        mapView.addOnDidFailLoadingMapListener(listener)
        onDispose { mapView.removeOnDidFailLoadingMapListener(listener) }
    }
    val effectiveUrl = if (useFallback && fallbackStyleUrl != null) fallbackStyleUrl else styleUrl

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(Unit) {
        mapView.getMapAsync { m ->
            m.uiSettings.isLogoEnabled = false
            if (!interactive) {
                // Reine Vorschau: keine Gesten, Attribution als eigener Text in der Karte
                m.uiSettings.setAllGesturesEnabled(false)
                m.uiSettings.isAttributionEnabled = false
                m.uiSettings.isCompassEnabled = false
                m.cameraPosition = CameraPosition.Builder().target(LatLng(lat, lon)).zoom(zoom).build()
                mapRef = m
                onMap(m)
                return@getMapAsync
            }
            m.uiSettings.isAttributionEnabled = true
            m.uiSettings.attributionGravity = Gravity.TOP or Gravity.START
            val top = with(density) { 96.dp.roundToPx() }
            m.uiSettings.setAttributionMargins(with(density) { 12.dp.roundToPx() }, top, 0, 0)
            m.uiSettings.isCompassEnabled = true
            m.uiSettings.setCompassMargins(0, top, with(density) { 60.dp.roundToPx() }, 0)
            m.uiSettings.isRotateGesturesEnabled = false
            m.setMaxZoomPreference(12.0)
            m.setMinZoomPreference(2.0)
            m.cameraPosition = CameraPosition.Builder().target(LatLng(lat, lon)).zoom(zoom).build()
            mapRef = m
            onMap(m)
        }
    }

    LaunchedEffect(mapRef, effectiveUrl) {
        val m = mapRef ?: return@LaunchedEffect
        if (loadedUrl == effectiveUrl) return@LaunchedEffect
        loadedUrl = effectiveUrl
        m.setStyle(Style.Builder().fromUri(effectiveUrl)) { s -> onStyle(s) }
    }

    // Automatische Zentrierung bei Ortswechsel
    LaunchedEffect(mapRef, lat, lon) {
        mapRef?.animateCamera(CameraUpdateFactory.newLatLng(LatLng(lat, lon)), 500)
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun installRadarLayers(style: Style, t: RadarTimeline, visibleIndex: Int) {
    // Alte Radar-Ebenen entfernen
    var i = 0
    while (style.getLayer("radar-layer-$i") != null || style.getSource("radar-src-$i") != null) {
        style.removeLayer("radar-layer-$i")
        style.removeSource("radar-src-$i")
        i++
    }
    val below = style.layers.firstOrNull { it is SymbolLayer }?.id
    t.frames.forEachIndexed { idx, f ->
        val tiles = TileSet("2.2.0", f.tileUrl)
        tiles.setMaxZoom(t.maxZoom)
        style.addSource(RasterSource("radar-src-$idx", tiles, t.tileSize))
        val layer = RasterLayer("radar-layer-$idx", "radar-src-$idx").withProperties(
            PropertyFactory.rasterOpacity(if (idx == visibleIndex) RADAR_OPACITY else 0f),
            PropertyFactory.rasterFadeDuration(0f),
        )
        if (below != null) style.addLayerBelow(layer, below) else style.addLayer(layer)
    }
}

private fun installLocation(style: Style, lat: Double, lon: Double) {
    val existing = style.getSourceAs<GeoJsonSource>("me-src")
    if (existing != null) {
        existing.setGeoJson(Point.fromLngLat(lon, lat))
        return
    }
    style.addSource(GeoJsonSource("me-src", Point.fromLngLat(lon, lat)))
    style.addLayer(
        CircleLayer("me-halo", "me-src").withProperties(
            PropertyFactory.circleRadius(16f), PropertyFactory.circleColor("#4FB3F6"), PropertyFactory.circleOpacity(0.25f),
        ),
    )
    style.addLayer(
        CircleLayer("me-dot", "me-src").withProperties(
            PropertyFactory.circleRadius(7f), PropertyFactory.circleColor("#4FB3F6"),
            PropertyFactory.circleStrokeColor("#FFFFFF"), PropertyFactory.circleStrokeWidth(2.5f),
        ),
    )
}

// ------------------------------------------------------------------------------------------------
// Vorschau auf der Startseite (Live-Karte mit Zeitleiste)
// ------------------------------------------------------------------------------------------------

/** Steuerung/Zustand der Radar-Vorschau, damit die Startseiten-Kachel eigene Bedienelemente zeichnen kann. */
class RadarPreviewState(playing: Boolean) {
    var frameTimes by mutableStateOf<List<Long>>(emptyList())
    var index by mutableIntStateOf(0)
    var playing by mutableStateOf(playing)
    var failed by mutableStateOf(false)
    var providerName by mutableStateOf<String?>(null)
    var supportsSnow by mutableStateOf(false)
    val isLatest: Boolean get() = frameTimes.isNotEmpty() && index == frameTimes.lastIndex
}

@Composable
fun rememberRadarPreviewState(): RadarPreviewState {
    val animate = de.wetterapp.mobile.ui.theme.LocalAnimationsEnabled.current
    return remember { RadarPreviewState(playing = animate) }
}

/**
 * Radar-Vorschau der Startseite als nicht-interaktive Live-Karte (MapLibre, TextureView, dunkle Karte
 * mit Ortsnamen). Zeigt die letzten zwei Stunden in 20-Minuten-Schritten; Wiedergabe über [state].
 */
@Composable
fun RadarPreview(lat: Double, lon: Double, state: RadarPreviewState, modifier: Modifier = Modifier, zoom: Double = 8.0) {
    val context = LocalContext.current
    val app = context.applicationContext as WetterApp
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var timeline by remember { mutableStateOf<RadarTimeline?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var installedFor by remember { mutableStateOf<Pair<Style, Long>?>(null) }
    val provider = settings?.radarProvider

    LaunchedEffect(lat, lon, provider) {
        if (provider == null) return@LaunchedEffect
        while (true) {
            val t = app.container.weather.radarTimeline(lat, lon).getOrNull()
            if (t != null) {
                val past = t.frames.filter { !it.isForecast }
                val latest = past.lastOrNull()
                val chosen = if (latest == null) emptyList() else past.filter {
                    latest.time - it.time <= 120 * 60_000L && (latest.time - it.time) % (20 * 60_000L) < 60_000L
                }
                if (chosen.isNotEmpty()) {
                    timeline = t.copy(frames = chosen)
                    state.frameTimes = chosen.map { it.time }
                    state.providerName = t.providerName
                    state.supportsSnow = t.supportsSnow
                    state.failed = false
                } else state.failed = timeline == null
            } else state.failed = timeline == null
            delay(10 * 60_000L)
        }
    }
    LaunchedEffect(style, timeline) {
        val s = style ?: return@LaunchedEffect
        val t = timeline ?: return@LaunchedEffect
        if (installedFor?.first === s && installedFor?.second == t.fetchedAt) return@LaunchedEffect
        state.index = t.frames.lastIndex
        installRadarLayers(s, t, state.index)
        installLocation(s, lat, lon)
        installedFor = s to t.fetchedAt
    }
    // Sichtbares Bild umschalten
    LaunchedEffect(installedFor, state.index) {
        val s = style ?: return@LaunchedEffect
        val t = timeline ?: return@LaunchedEffect
        if (installedFor == null) return@LaunchedEffect
        t.frames.indices.forEach { i ->
            s.getLayer("radar-layer-$i")?.setProperties(PropertyFactory.rasterOpacity(if (i == state.index) 0.85f else 0f))
        }
    }
    // Wiedergabe
    LaunchedEffect(installedFor, state.playing) {
        val t = timeline ?: return@LaunchedEffect
        if (installedFor == null || !state.playing || t.frames.size < 2) return@LaunchedEffect
        while (state.playing) {
            delay(if (state.index == t.frames.lastIndex) 1800 else 700)
            state.index = (state.index + 1) % t.frames.size
        }
    }

    Box(modifier) {
        MapLibreView(
            styleUrl = MapStyle.STANDARD.url,
            lat = lat, lon = lon,
            onMap = {}, onStyle = { darkenStyle(it); style = it },
            modifier = Modifier.fillMaxSize(), interactive = false, zoom = zoom,
        )
    }
}

/**
 * Färbt den Standard-Kartenstil (OpenFreeMap Liberty, mit Ortsnamen) für die Vorschau dunkel ein –
 * passend zum App-Design. Gebäude, POIs und Straßenschilder werden ausgeblendet, Ortsnamen hell mit Halo.
 */
private fun darkenStyle(style: Style) {
    style.layers.forEach { l ->
        val id = l.id.lowercase()
        runCatching {
            when (l) {
                is BackgroundLayer -> l.setProperties(PropertyFactory.backgroundColor("#1D2731"))
                is FillExtrusionLayer -> l.setProperties(PropertyFactory.visibility(Property.NONE))
                is FillLayer -> when {
                    "water" in id || "ocean" in id || "lake" in id -> l.setProperties(PropertyFactory.fillColor("#13263A"), PropertyFactory.fillOutlineColor("#13263A"))
                    "building" in id -> l.setProperties(PropertyFactory.visibility(Property.NONE))
                    listOf("park", "wood", "forest", "grass", "landcover", "nature", "farmland", "scrub").any { it in id } ->
                        l.setProperties(PropertyFactory.fillColor("#22332B"), PropertyFactory.fillOpacity(0.55f))
                    else -> l.setProperties(PropertyFactory.fillColor("#26313D"), PropertyFactory.fillOpacity(0.45f))
                }
                is LineLayer -> when {
                    "water" in id || "river" in id || "stream" in id || "canal" in id -> l.setProperties(PropertyFactory.lineColor("#1E3A57"))
                    "boundary" in id || "admin" in id -> l.setProperties(PropertyFactory.lineColor("#7B889A"), PropertyFactory.lineOpacity(0.7f))
                    "casing" in id -> l.setProperties(PropertyFactory.lineColor("#222C38"))
                    else -> l.setProperties(PropertyFactory.lineColor("#3E4A5B"))
                }
                is SymbolLayer -> when {
                    listOf("poi", "shield", "housenum", "oneway", "aeroway", "airport").any { it in id } ->
                        l.setProperties(PropertyFactory.visibility(Property.NONE))
                    else -> l.setProperties(
                        PropertyFactory.textColor("#DCE6F0"), PropertyFactory.textHaloColor("#0D1520"),
                        PropertyFactory.textHaloWidth(1.5f), PropertyFactory.iconOpacity(0.6f),
                    )
                }
                else -> Unit
            }
        }
    }
}

/** Länge einer „runden“ Maßstabsstrecke (km) und ihre Breite in dp für die Kartenvorschau. */
fun radarScale(lat: Double, zoom: Double, maxDp: Float): Pair<Int, Float> {
    // MapLibre: 512 dp pro Kachel → Meter je dp
    val metersPerDp = 40_075_016.686 * kotlin.math.cos(Math.toRadians(lat)) / (512.0 * Math.pow(2.0, zoom))
    val candidates = listOf(1, 2, 5, 10, 20, 50, 100, 200)
    val km = candidates.lastOrNull { it * 1000 / metersPerDp <= maxDp } ?: 1
    return km to (km * 1000 / metersPerDp).toFloat()
}
