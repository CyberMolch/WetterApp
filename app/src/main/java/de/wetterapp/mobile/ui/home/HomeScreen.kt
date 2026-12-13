package de.wetterapp.mobile.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.data.repo.DashboardState
import de.wetterapp.mobile.data.repo.WeatherRepository
import de.wetterapp.mobile.domain.DailyPoint
import de.wetterapp.mobile.domain.DashboardTile
import de.wetterapp.mobile.domain.EaqiLevel
import de.wetterapp.mobile.domain.Feature
import de.wetterapp.mobile.domain.Fmt
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.Ground
import de.wetterapp.mobile.domain.GroundData
import de.wetterapp.mobile.domain.HourlyPoint
import de.wetterapp.mobile.domain.MinutePoint
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.domain.PollenData
import de.wetterapp.mobile.domain.PollenLevel
import de.wetterapp.mobile.domain.PollenScale
import de.wetterapp.mobile.domain.ProviderOptions
import de.wetterapp.mobile.domain.Seasonal
import de.wetterapp.mobile.domain.SnowData
import de.wetterapp.mobile.domain.Units
import de.wetterapp.mobile.domain.WeatherAlert
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WeatherData
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.AutoText
import de.wetterapp.mobile.ui.components.CardHeader
import de.wetterapp.mobile.ui.components.ChoiceDialog
import de.wetterapp.mobile.ui.components.GlassCard
import de.wetterapp.mobile.ui.components.IconCircleButton
import de.wetterapp.mobile.ui.components.LoadingBox
import de.wetterapp.mobile.ui.components.MessageCard
import de.wetterapp.mobile.ui.components.MountainArt
import de.wetterapp.mobile.ui.components.Pill
import de.wetterapp.mobile.ui.components.ScaleBar
import de.wetterapp.mobile.ui.components.TempRangeBar
import de.wetterapp.mobile.ui.components.ThinDivider
import de.wetterapp.mobile.ui.components.VerticalDivider
import de.wetterapp.mobile.ui.components.WeatherArt
import de.wetterapp.mobile.ui.components.WeatherGlyph
import de.wetterapp.mobile.ui.components.WeatherScene
import de.wetterapp.mobile.ui.components.appear
import de.wetterapp.mobile.ui.components.scaleColor
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.radar.RadarPreview
import de.wetterapp.mobile.ui.radar.radarScale
import de.wetterapp.mobile.ui.radar.rememberRadarPreviewState
import de.wetterapp.mobile.ui.theme.LocalAnimationsEnabled
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WDims
import de.wetterapp.mobile.ui.theme.WType
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MainViewModel,
    onOpenLocations: () -> Unit,
    onSearch: () -> Unit,
    onWarnings: () -> Unit,
    onForecast: () -> Unit,
    onDay: (String) -> Unit,
    onRadar: () -> Unit,
    onSnow: () -> Unit,
    onPollen: () -> Unit,
    onAir: () -> Unit,
    onAstro: () -> Unit,
    onSettings: () -> Unit,
    onRequestLocation: () -> Unit,
) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val locating by vm.locating.collectAsStateWithLifecycle()
    val locationMessage by vm.locationMessage.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    var showProviderPicker by remember { mutableStateOf(false) }
    var showRadarPicker by remember { mutableStateOf(false) }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }

    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = { vm.refresh(true) }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 0.dp),
            verticalArrangement = Arrangement.spacedBy(WDims.CardGap),
        ) {
            item { Header(state, onTitle = onOpenLocations, onSearch = onSearch, onBell = onWarnings) }
            val place = state.place
            if (place == null) {
                item { NoPlaceCard(locating = locating, onLocate = onRequestLocation, onSearch = onSearch) }
            } else {
                locationMessage?.let { msg ->
                    item { MessageCard(msg, actionLabel = "OK", onAction = { vm.clearLocationMessage() }) }
                }
                val weather = state.weather.data
                if (state.weather.error != null) {
                    item {
                        MessageCard(
                            if (weather == null) state.weather.error!! else "Offline/Fehler – angezeigt werden gespeicherte Daten. (${state.weather.error})",
                            icon = AppIcons.Warning, tint = WColors.Sun,
                            actionLabel = "Erneut", onAction = { vm.refresh(true) },
                        )
                    }
                }
                if (weather == null) {
                    val alerts = state.alerts.data?.alerts.orEmpty()
                    if (alerts.isNotEmpty()) item { AlertBanner(alerts, place.timezone, now, onWarnings) }
                    if (state.weather.loading || state.weather.error == null) item { LoadingBox(text = "Lade Wetterdaten für ${place.name} …") }
                } else {
                    item(key = "current") {
                        Box(Modifier.appear(0)) {
                            CurrentWeather(state, weather, units, now, online, onSource = { showProviderPicker = true }, onWarnings = onWarnings, onAstro = onAstro)
                        }
                    }
                    // Kacheln in der vom Nutzer gewählten Reihenfolge; Schnee/Sonne saisonal (Seasonal).
                    Seasonal.visibleTiles(settings, state.snow.data).forEachIndexed { idx, tile ->
                        val n = idx + 1
                        when (tile) {
                            DashboardTile.RADAR -> item(key = "radar") {
                                Box(Modifier.appear(n)) { RadarCard(state, weather.timezone, onRadar, onChooseSource = { showRadarPicker = true }) }
                            }
                            DashboardTile.HOURLY -> item(key = "hourly") {
                                Box(Modifier.appear(n)) { HourlyCard(weather, state.ground.data, units, now, onForecast) }
                            }
                            DashboardTile.POLLEN -> item(key = "pollen") { Box(Modifier.appear(n)) { GroundPollenCard(state, units, now, onPollen) } }
                            DashboardTile.DAILY -> item(key = "daily") { Box(Modifier.appear(n)) { DailyCard(weather, place, units, onForecast, onDay) } }
                            DashboardTile.SNOW -> item(key = "snow") {
                                Box(Modifier.appear(n)) {
                                    SnowCard(state.snow.data, state.snow.unsupported || (state.snow.error != null && state.snow.data == null), units, onSnow)
                                }
                            }
                            DashboardTile.SUN -> item(key = "sun") { Box(Modifier.appear(n)) { SunCard(weather, units, now, onAstro) } }
                            DashboardTile.DETAILS -> item(key = "details") {
                                Box(Modifier.appear(n)) { DetailStrip(weather, state, units, now, onForecast, onAstro, onAir) }
                            }
                        }
                    }
                    item { SourceFooter(weather, state) }
                }
            }
            item {
                Column {
                    Spacer(Modifier.height(WDims.NavHeight + 26.dp))
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }

    if (showProviderPicker) {
        ChoiceDialog(
            title = "Wetteranbieter",
            options = ProviderOptions.weather,
            selected = settings.weatherProvider,
            label = { it.displayName },
            description = { ProviderOptions.description(it, Feature.WEATHER) },
            onSelect = { vm.setProvider("weather", it) },
            onDismiss = { showProviderPicker = false },
        )
    }
    if (showRadarPicker) {
        ChoiceDialog(
            title = "Radar-Typ",
            options = ProviderOptions.radar,
            selected = settings.radarProvider,
            label = { it.displayName },
            description = { ProviderOptions.description(it, Feature.RADAR) },
            onSelect = { vm.setProvider("radar", it) },
            onDismiss = { showRadarPicker = false },
        )
    }
}

// ------------------------------------------------------------------------------------------------
// Kopfzeile: Logo + App-Name | Ort, PLZ, Landkreis, Gelände | Suche, Glocke
// ------------------------------------------------------------------------------------------------

private fun placeTitle(place: Place?): String =
    if (place == null) "Ort wählen" else listOfNotNull(place.name, place.postcode?.takeIf { it.isNotBlank() }).joinToString(", ")

private fun placeSubtitle(place: Place?, weather: WeatherData?): String {
    if (place == null) return "Kein Ort gewählt"
    // In Deutschland ist der OSM-„county“ stets ein Landkreis (kreisfreie Städte haben keinen).
    val district = place.district?.takeIf { it.isNotBlank() && it != place.name }?.let { d ->
        if (place.countryCode.equals("DE", true) && !d.contains("kreis", true) && !d.contains("Region", true) && !place.isCurrentLocation) "Landkreis $d" else d
    }
    val area = district ?: place.region ?: place.country
    val elev = place.elevation ?: weather?.elevation
    val terrain = Ground.terrain(elev)?.let { t -> if (elev != null) "$t (${elev.roundToInt()} m ü. NN)" else t }
    return listOfNotNull(area, terrain).joinToString(" • ").ifBlank { place.title }
}

@Composable
private fun Header(state: DashboardState, onTitle: () -> Unit, onSearch: () -> Unit, onBell: () -> Unit) {
    val place = state.place
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
            // App-Name nur, wenn der Ortsname daneben noch vollständig Platz hat
            val wide = maxWidth >= 380.dp && placeTitle(place).length <= 16
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLogo(Modifier.size(30.dp))
                if (wide) {
                    Spacer(Modifier.width(7.dp))
                    Text("WetterApp", style = WType.Brand)
                }
                Spacer(Modifier.width(8.dp))
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClick = onTitle).padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.Pin, null, tint = WColors.Pin, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        AutoText(placeTitle(place), WType.PlaceTitle, Modifier.weight(1f, fill = false), minSize = 12.sp)
                        Icon(AppIcons.TriangleDown, "Ort wechseln", tint = WColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    AutoText(
                        placeSubtitle(place, state.weather.data), WType.Subtitle.copy(fontSize = 11.5.sp, color = WColors.TextSecondary),
                        minSize = 8.sp, textAlign = TextAlign.Center,
                    )
                }
                IconCircleButton(AppIcons.Search, "Ort suchen", onSearch, size = 40.dp)
                Box {
                    IconCircleButton(AppIcons.Bell, "Unwetterwarnungen", onBell, size = 40.dp)
                    val alerts = state.alerts.data?.alerts.orEmpty()
                    val dotColor = if (alerts.isEmpty()) WColors.AccentLight else WColors.WarningColors[alerts.maxOf { it.severity.level }] ?: WColors.HighRed
                    Box(
                        Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = 7.dp).size(9.dp).clip(CircleShape).background(dotColor)
                            .border(1.5.dp, WColors.BgTopRight, CircleShape),
                    )
                }
            }
        }
        ThinDivider(color = WColors.HeaderDivider.copy(alpha = 0.7f))
    }
}

/** App-Logo: Globus mit kreisendem Radarstrahl (bei aktivierten Animationen). */
@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    val animate = LocalAnimationsEnabled.current
    val sweep = if (animate) rememberInfiniteTransition(label = "logo").animateFloat(
        0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "sweep",
    ) else null
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(Brush.radialGradient(listOf(Color(0xFF6FD0FF), Color(0xFF2A7CC4), Color(0xFF0E2F57)), center = c + Offset(-r * 0.3f, -r * 0.3f), radius = r * 1.5f), r, c)
        val line = Color(0x88DDF2FF)
        val sw = r * 0.07f
        drawCircle(line, r * 0.98f, c, style = Stroke(sw))
        drawOval(line, topLeft = Offset(c.x - r * 0.45f, c.y - r), size = Size(r * 0.9f, r * 2f), style = Stroke(sw))
        drawLine(line, Offset(c.x - r, c.y), Offset(c.x + r, c.y), sw)
        drawLine(line, Offset(c.x - r * 0.86f, c.y - r * 0.5f), Offset(c.x + r * 0.86f, c.y - r * 0.5f), sw * 0.8f)
        drawLine(line, Offset(c.x - r * 0.86f, c.y + r * 0.5f), Offset(c.x + r * 0.86f, c.y + r * 0.5f), sw * 0.8f)
        rotate(sweep?.value ?: 300f, c) {
            drawArc(
                Brush.sweepGradient(listOf(Color(0x0080FFD0), Color(0x0080FFD0), Color(0x9980FFD0)), center = c),
                startAngle = 250f, sweepAngle = 60f, useCenter = true,
                topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
            )
            drawLine(Color(0xFFB8FFE6), c, Offset(c.x + r * 0.95f * kotlin.math.cos(Math.toRadians(310.0)).toFloat(), c.y + r * 0.95f * kotlin.math.sin(Math.toRadians(310.0)).toFloat()), sw * 1.2f, StrokeCap.Round)
        }
        drawCircle(Color.White, r * 0.1f, c)
    }
}

@Composable
private fun NoPlaceCard(locating: Boolean, onLocate: () -> Unit, onSearch: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), padding = PaddingValues(18.dp)) {
        Text("Willkommen bei der WetterApp", style = WType.Title)
        Spacer(Modifier.height(6.dp))
        Text(
            "Wähle deinen Standort oder suche einen beliebigen Ort weltweit (auch per Postleitzahl).",
            style = WType.Body.copy(color = WColors.TextSecondary),
        )
        Spacer(Modifier.height(14.dp))
        Button(onClick = onLocate, enabled = !locating, colors = ButtonDefaults.buttonColors(containerColor = WColors.Accent), modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.MyLocation, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (locating) "Standort wird ermittelt …" else "Aktuellen Standort verwenden")
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(onClick = onSearch, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Search, null, tint = WColors.AccentLight, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ort suchen", color = WColors.AccentLight)
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Amtliche Warnung
// ------------------------------------------------------------------------------------------------

/** „heute 18:00 Uhr“, „morgen 06:00 Uhr“ oder „Fr., 11. Dez., 18:00“. */
private fun untilLabel(ms: Long, tz: String?, now: Long): String {
    val zone = Fmt.zone(tz)
    val d = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when (d) {
        today -> "heute ${Fmt.time(ms, tz)} Uhr"
        today.plusDays(1) -> "morgen ${Fmt.time(ms, tz)} Uhr"
        else -> Fmt.dateTimeShort(ms, tz)
    }
}

private fun firstSentence(text: String, max: Int = 110): String {
    val t = text.replace('\n', ' ').trim()
    val cut = t.indexOf(". ").takeIf { it in 10..max } ?: -1
    val s = if (cut > 0) t.substring(0, cut) else t
    return if (s.length > max) s.take(max - 1).trimEnd() + "…" else s
}

/** DWD-Ereignisnamen kommen in Großbuchstaben („GLÄTTE“) – für die Anzeige in normale Schreibweise bringen. */
private fun eventTitle(raw: String): String {
    val small = setOf("und", "mit", "vor", "von", "bis", "in", "über", "oder", "im", "am")
    return raw.trim().split(Regex("\\s+")).joinToString(" ") { w ->
        val lw = w.lowercase(Locale.GERMANY)
        when {
            lw in small -> lw
            w.length <= 2 -> w
            else -> lw.split('-').joinToString("-") { part -> part.replaceFirstChar { it.titlecase(Locale.GERMANY) } }
        }
    }
}

/**
 * Amtliche Warnung, ruhig gestaltet: dunkle Karte mit Farbleiste in Warnstufenfarbe, Symbol im Kreis,
 * Ereignis in normaler Schreibweise, Stufenanzeige (1–4) und Gültigkeit. Details per Tippen.
 */
@Composable
private fun AlertBanner(alerts: List<WeatherAlert>, tz: String?, now: Long, onClick: () -> Unit) {
    val sorted = alerts.sortedByDescending { it.severity.level }
    val top = sorted.first()
    val level = top.severity.level
    val color = WColors.WarningColors[level] ?: WColors.HighRed
    val events = sorted.map { eventTitle(it.event) }.filter { it.isNotBlank() }.distinct()
    val title = events.take(2).joinToString(" & ").ifBlank { top.headline.ifBlank { "Wetterwarnung" } }
    val more = (events.size - 2).coerceAtLeast(0)
    val shape = RoundedCornerShape(16.dp)
    val animate = LocalAnimationsEnabled.current
    val pulse = if (animate && level >= 3) rememberInfiniteTransition(label = "alert").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "pulse",
    ).value else 0f

    Row(
        Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding)
            .clip(shape)
            .background(Color(0xEB111B28))
            .border(1.dp, color.copy(alpha = 0.35f), shape)
            .drawBehind {
                // Farbleiste links in Warnstufenfarbe + leichter Farbschimmer
                drawRect(Brush.horizontalGradient(listOf(color.copy(alpha = 0.16f), Color.Transparent), endX = size.width * 0.55f))
                drawRect(color, size = Size(4.dp.toPx(), size.height))
            }
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            if (pulse > 0f) {
                Box(
                    Modifier.size(40.dp).graphicsLayer { scaleX = 1f + pulse * 0.35f; scaleY = 1f + pulse * 0.35f; alpha = 1f - pulse }
                        .clip(CircleShape).background(color.copy(alpha = 0.35f)),
                )
            }
            Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(AppIcons.Warning, null, tint = color, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, style = WType.RowBold.copy(fontSize = 16.sp, lineHeight = 20.sp, color = WColors.TextPrimary),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                if (more > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "+$more", style = WType.Caption.copy(color = WColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF)).padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (level in 1..4) {
                    // Stufenanzeige: 4 Segmente, gefüllt bis zur Warnstufe
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (k in 1..4) {
                            Box(
                                Modifier.width(11.dp).height(5.dp).clip(RoundedCornerShape(2.dp))
                                    .background(if (k <= level) (WColors.WarningColors[k] ?: color) else Color(0x33FFFFFF)),
                            )
                        }
                    }
                    Spacer(Modifier.width(7.dp))
                    Text("Stufe $level · ${top.severity.label}", style = WType.Caption.copy(color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Text(top.severity.label, style = WType.Caption.copy(color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                listOfNotNull("Amtlich · DWD", top.expires?.let { "bis ${untilLabel(it, tz, now)}" }).joinToString(" · "),
                style = WType.Caption.copy(color = WColors.TextSecondary, fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(AppIcons.ChevronRight, "Details", tint = WColors.TextSecondary, modifier = Modifier.size(18.dp))
    }
}

// ------------------------------------------------------------------------------------------------
// Aktuelles Wetter über animierter, wetterabhängiger Szene
// ------------------------------------------------------------------------------------------------

private fun currentHour(weather: WeatherData, now: Long): HourlyPoint? =
    weather.hourly.lastOrNull { it.time <= now } ?: weather.hourly.firstOrNull()

private fun today(weather: WeatherData): DailyPoint? {
    val d = java.time.LocalDate.now(Fmt.zone(weather.timezone)).toString()
    return weather.daily.firstOrNull { it.date == d } ?: weather.daily.firstOrNull()
}

@Composable
private fun CurrentWeather(
    state: DashboardState,
    weather: WeatherData,
    units: Units,
    now: Long,
    online: Boolean,
    onSource: () -> Unit,
    onWarnings: () -> Unit,
    onAstro: () -> Unit,
) {
    val cur = weather.current
    val hour = currentHour(weather, now)
    val day = today(weather)
    val demo = de.wetterapp.mobile.ui.components.SceneDemo
    val condition = demo.condition.value
        ?: cur?.condition?.takeIf { it != WeatherCondition.UNKNOWN } ?: hour?.condition ?: WeatherCondition.UNKNOWN
    val isDay = demo.night.value?.not() ?: cur?.isDay ?: hour?.isDay ?: true
    val soil = state.ground.data?.soilAt(now)
    val snowCm = state.snow.data?.valleyDepthCm ?: hour?.snowDepth?.times(100)
    val snowOnGround = demo.snow.value ?: ((snowCm ?: 0.0) >= 0.5)
    val wind = cur?.windSpeed ?: hour?.windSpeed
    val windDir = cur?.windDirection ?: hour?.windDirection
    val elevation = demo.elevation.value ?: state.place?.elevation ?: weather.elevation
    val alerts = state.alerts.data?.alerts.orEmpty()

    Box(Modifier.fillMaxWidth()) {
        WeatherScene(condition, isDay, elevation, snowOnGround, wind, windDir, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
            StatusLine(state, weather, now, online, onSource)
            if (alerts.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                AlertBanner(alerts, weather.timezone, now, onWarnings)
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val artW: Dp = (maxWidth * 0.40f).coerceIn(124.dp, 176.dp)
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AKTUELLES WETTER", style = WType.HeroLabel)
                        val tempText = units.tempSignedUnit(cur?.temperature ?: hour?.temperature)
                        if (LocalAnimationsEnabled.current) {
                            AnimatedContent(
                                targetState = tempText,
                                transitionSpec = {
                                    (slideInVertically(tween(380)) { it / 2 } + fadeIn(tween(380))) togetherWith
                                        (slideOutVertically(tween(300)) { -it / 2 } + fadeOut(tween(300)))
                                },
                                label = "temp",
                            ) { t -> AutoText(t, WType.TemperatureHero, minSize = 40.sp) }
                        } else {
                            AutoText(tempText, WType.TemperatureHero, minSize = 40.sp)
                        }
                        AutoText(condition.label, WType.ConditionHero, minSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        val feels = cur?.feelsLike ?: hour?.feelsLike
                        AutoText(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = WColors.HighRed)) { append("▲ ") }
                                append(units.tempSignedUnit(day?.tempMax))
                                withStyle(SpanStyle(color = WColors.TextTertiary)) { append("  •  ") }
                                withStyle(SpanStyle(color = WColors.LowBlue)) { append("▼ ") }
                                append(units.tempSignedUnit(day?.tempMin))
                                if (feels != null) {
                                    withStyle(SpanStyle(color = WColors.TextTertiary)) { append("  •  ") }
                                    append("Gefühlt: ${units.tempSignedUnit(feels)}")
                                }
                            },
                            WType.HeroMeta, minSize = 10.sp,
                        )
                    }
                    WeatherArt(condition, isDay, Modifier.width(artW).height(artW * 0.86f))
                }
            }
            Spacer(Modifier.height(14.dp))
            InfoStrip(weather, hour, units, snowCm, soil?.temp0, onAstro)
        }
    }
}

@Composable
private fun StatusLine(state: DashboardState, weather: WeatherData, now: Long, online: Boolean, onSource: () -> Unit) {
    val fetched = state.weather.fetchedAt
    val stale = state.weather.isStale(WeatherRepository.STALE_WEATHER, now)
    val warn = stale || !online
    val status = when {
        !online -> "Offline · Stand " + if (fetched == null) "unbekannt" else Fmt.relative(fetched, now)
        state.refreshing && fetched == null -> "Wird geladen …"
        fetched != null -> "Aktualisiert ${Fmt.relative(fetched, now)}"
        else -> "Noch keine Daten"
    }
    val pill = Modifier.clip(RoundedCornerShape(50)).background(Color(0x8C0E1A2B)).border(1.dp, Color(0x334B5F78), RoundedCornerShape(50))
    Column(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(pill.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (warn) WColors.Sun else Color(0xFF5BD08A)))
                Spacer(Modifier.width(6.dp))
                Text(status, style = WType.StatusLine.copy(color = if (warn) WColors.Sun else WColors.TextSecondary), maxLines = 1)
            }
            Row(pill.clickable(onClick = onSource).padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(weather.providerName, style = WType.StatusLine.copy(color = WColors.TextSource), maxLines = 1)
                Icon(AppIcons.TriangleDown, "Wetteranbieter wählen", tint = WColors.TextSecondary, modifier = Modifier.size(14.dp))
            }
        }
        if (stale) {
            Spacer(Modifier.height(3.dp))
            Text("Daten veraltet – zum Aktualisieren nach unten ziehen", style = WType.Caption.copy(color = WColors.Sun))
        }
    }
}

@Composable
private fun InfoStrip(weather: WeatherData, hour: HourlyPoint?, units: Units, snowCm: Double?, soilTemp: Double?, onUv: () -> Unit) {
    val cur = weather.current
    val wind = cur?.windSpeed ?: hour?.windSpeed
    val gust = cur?.windGust ?: hour?.windGust
    val dir = cur?.windDirection ?: hour?.windDirection
    val hum = cur?.humidity ?: hour?.humidity
    val precip = hour?.precipitation ?: cur?.precipitation
    val shape = RoundedCornerShape(12.dp)
    val windText = buildString {
        append("${units.windSpeed(wind)} ${Geo.compass(dir)}")
        if (gust != null && wind != null && gust > wind + 3) append(" (Böen ${units.windSpeed(gust).substringBefore(' ')})")
    }
    val humText = Fmt.percent(hum) + (precip?.let { " (${units.precipitation(it)})" } ?: "")
    val showSnow = (snowCm ?: 0.0) >= 0.5
    val uv = cur?.uvIndex ?: hour?.uvIndex
    val items: List<@Composable (Modifier) -> Unit> = listOf(
        { m -> StripItem(AppIcons.Wind, WColors.AccentLight, windText, m, null) },
        { m -> StripItem(AppIcons.Drop, WColors.Drop, humText, m, null) },
        { m ->
            if (showSnow) StripItem(AppIcons.Snowflake, Color(0xFFBFE3FF), "${units.snowCm(snowCm)} Schnee", m, null)
            else StripItem(AppIcons.Sun, WColors.Sun, if (uv != null) "UV-Index ${uv.roundToInt()}" else "UV: k. A.", m, onUv)
        },
        { m -> StripItem(AppIcons.Thermometer, WColors.TextSecondary, "Boden: ${units.tempSignedUnit(soilTemp)}", m, null) },
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding).clip(shape)
            .background(Color(0xBF0F1A29)).border(1.dp, Color(0x664B5F78), shape),
    ) {
        if (maxWidth >= 460.dp) {
            // Breite Displays: eine Zeile wie im Entwurf
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                items[0](Modifier.weight(1.45f)); items[1](Modifier.weight(1.1f)); items[2](Modifier.weight(1f)); items[3](Modifier.weight(1f))
            }
        } else {
            // Telefone: 2 × 2, damit die Werte gut lesbar groß bleiben
            Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    items[0](Modifier.weight(1.2f)); VerticalDivider(); items[1](Modifier.weight(1f))
                }
                ThinDivider(Modifier.padding(vertical = 5.dp), color = Color(0x334B5F78))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    items[2](Modifier.weight(1.2f)); VerticalDivider(); items[3](Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StripItem(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, text: String, modifier: Modifier, onClick: (() -> Unit)?) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(5.dp))
        AutoText(text, WType.Strip.copy(fontSize = 14.sp), minSize = 8.sp)
    }
}

// ------------------------------------------------------------------------------------------------
// Live-Wetterradar: dunkle Karte mit Ortsnamen, Live-Kennzeichen, Radar-Typ, Maßstab, Zeitleiste
// ------------------------------------------------------------------------------------------------

@Composable
private fun RadarCard(state: DashboardState, tz: String, onOpen: () -> Unit, onChooseSource: () -> Unit) {
    val place = state.place ?: return
    val ps = rememberRadarPreviewState()
    val region = place.district?.removePrefix("Landkreis ")?.removePrefix("Kreis ")?.takeIf { it.isNotBlank() } ?: place.name
    val zoom = 8.0
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding)) {
        CardHeader(AppIcons.Broadcast, "Live-Wetterradar ($region)", action = "Vollbild", onAction = onOpen)
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1B2530))
                .border(1.dp, Color(0x553B4F68), RoundedCornerShape(12.dp)),
        ) {
            RadarPreview(place.lat, place.lon, ps, Modifier.fillMaxSize(), zoom = zoom)
            // Die Karte selbst nimmt keine Gesten an – Tippen öffnet das Vollbild-Radar.
            Box(Modifier.matchParentSize().clickable(onClick = onOpen))
            val chip = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xD90E1A2B)).border(1.dp, Color(0x553B4F68), RoundedCornerShape(8.dp))

            // Live-Kennzeichen bzw. Zeit des gezeigten Bildes
            val frameTime = ps.frameTimes.getOrNull(ps.index)
            Row(Modifier.align(Alignment.TopStart).padding(8.dp).then(chip).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val liveAlpha = if (LocalAnimationsEnabled.current && ps.isLatest) {
                    rememberInfiniteTransition(label = "live").animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "liveDot").value
                } else 1f
                Box(Modifier.size(8.dp).graphicsLayer { alpha = liveAlpha }.clip(CircleShape).background(if (ps.isLatest) WColors.LiveRed else WColors.TextSecondary))
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        frameTime == null -> "LIVE"
                        ps.isLatest -> "LIVE (${Fmt.time(frameTime, tz)})"
                        else -> "${Fmt.time(frameTime, tz)} Uhr"
                    },
                    style = WType.RowBold.copy(fontSize = 12.sp, color = if (ps.isLatest) WColors.LiveRed else Color.White),
                )
            }
            // Radar-Typ (Quelle) wählbar
            Row(
                Modifier.align(Alignment.TopEnd).padding(8.dp).then(chip).clickable(onClick = onChooseSource).padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Radar-Typ: ", style = WType.Caption.copy(color = WColors.TextSecondary, fontSize = 11.sp))
                Text(if (ps.supportsSnow) "Schnee/Regen" else "Niederschlag", style = WType.Caption.copy(color = Color.White, fontSize = 11.sp))
                Icon(AppIcons.TriangleDown, "Radar-Typ wählen", tint = WColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
            // Maßstab
            val (km, barDp) = radarScale(place.lat, zoom, maxWidth.value * 0.22f)
            Column(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 50.dp)) {
                Text("$km km", style = WType.Caption.copy(color = Color.White, fontSize = 10.sp))
                Canvas(Modifier.width(barDp.dp).height(6.dp)) {
                    val sw = 1.5.dp.toPx()
                    val col = Color(0xE6FFFFFF)
                    drawLine(col, Offset(0f, size.height), Offset(size.width, size.height), sw)
                    drawLine(col, Offset(sw / 2, 0f), Offset(sw / 2, size.height), sw)
                    drawLine(col, Offset(size.width - sw / 2, 0f), Offset(size.width - sw / 2, size.height), sw)
                }
            }
            if (ps.frameTimes.isEmpty()) {
                Text(
                    if (ps.failed) "Radar derzeit nicht verfügbar" else "Radar wird geladen …",
                    style = WType.Body.copy(color = Color.White),
                    modifier = Modifier.align(Alignment.Center).then(chip).padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            // Zeitleiste mit Wiedergabe und Farblegende
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(6.dp).then(chip).padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(WColors.Accent.copy(alpha = 0.9f)).clickable { ps.playing = !ps.playing },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (ps.playing) AppIcons.Pause else AppIcons.Play, if (ps.playing) "Pause" else "Wiedergabe", tint = Color.White, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(ps.frameTimes.firstOrNull()?.let { Fmt.time(it, tz) } ?: "–", style = WType.Caption.copy(color = WColors.TextSecondary, fontSize = 11.sp))
                Spacer(Modifier.width(6.dp))
                val n = ps.frameTimes.size
                Canvas(
                    Modifier.weight(1f).height(18.dp).pointerInput(n) {
                        detectTapGestures { o ->
                            if (n > 1) {
                                ps.playing = false
                                ps.index = ((o.x / size.width) * (n - 1)).roundToInt().coerceIn(0, n - 1)
                            }
                        }
                    },
                ) {
                    val th = 4.dp.toPx()
                    val y = size.height / 2
                    drawRoundRect(WColors.Track, Offset(0f, y - th / 2), Size(size.width, th), androidx.compose.ui.geometry.CornerRadius(th / 2))
                    val frac = if (n > 1) ps.index / (n - 1).toFloat() else 1f
                    val x = size.width * frac
                    drawRoundRect(
                        Brush.horizontalGradient(listOf(WColors.Accent.copy(alpha = 0.6f), WColors.AccentLight)),
                        Offset(0f, y - th / 2), Size(x.coerceAtLeast(th), th), androidx.compose.ui.geometry.CornerRadius(th / 2),
                    )
                    drawCircle(Color.White, 6.dp.toPx(), Offset(x.coerceIn(6.dp.toPx(), size.width - 6.dp.toPx()), y))
                }
                Spacer(Modifier.width(6.dp))
                Text(frameTime?.let { Fmt.time(it, tz) } ?: "–", style = WType.Caption.copy(color = Color.White, fontSize = 11.sp))
                Spacer(Modifier.width(8.dp))
                val legend = if (ps.supportsSnow) listOf(Color(0xFFE9F6FF), Color(0xFF7FC2F5), Color(0xFF3F8BE8), Color(0xFFF2D338), Color(0xFFE53636), Color(0xFFC23BCB))
                else listOf(Color(0xFFB4F0F0), Color(0xFF1E8CDC), Color(0xFF1E46B4), Color(0xFFF0E61E), Color(0xFFE11E1E), Color(0xFFB41EB4))
                Canvas(Modifier.width(52.dp).height(7.dp)) {
                    drawRoundRect(Brush.horizontalGradient(legend), Offset.Zero, size, androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                }
            }
            Text(
                "© OpenFreeMap © OSM • ${ps.providerName ?: "Radar"}",
                style = WType.Caption.copy(fontSize = 8.sp, color = Color(0xB3FFFFFF)),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 46.dp),
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Schnee (volle Breite, mit 10-Tage-Verlauf)
// ------------------------------------------------------------------------------------------------

@Composable
private fun SnowCard(snow: SnowData?, unavailable: Boolean, units: Units, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), onClick = onClick) {
        CardHeader(AppIcons.Snowflake, "Schneehöhe & Wintersport", action = "Details", onAction = onClick)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MountainArt(Modifier.width(64.dp).height(54.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (snow == null) {
                    AutoText(if (unavailable) "Keine Daten verfügbar" else "Lade Schneedaten …", WType.Meta, minSize = 9.sp)
                } else {
                    SnowLine(units.snowValueOnly(snow.valleyDepthCm), units.snow.symbol, "im Tal" + (snow.valleyElevation?.let { " (${it.roundToInt()} m)" } ?: ""))
                    if (snow.mountain != null && snow.mountainDepthCm != null) {
                        SnowLine(units.snowValueOnly(snow.mountainDepthCm), units.snow.symbol, "am Berg (${snow.mountain.name})")
                    } else {
                        AutoText("Berg: Skigebiet unter „Schnee“ wählen", WType.Meta.copy(color = WColors.TextLink), minSize = 9.sp)
                    }
                }
            }
        }
        if (snow != null) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                SnowStat("Neuschnee 24 h", units.snowCm(snow.newSnow24hCm ?: 0.0, signed = true), Modifier.weight(1f))
                SnowStat("Prognose 72 h", units.snowCm(snow.expectedSnow72hCm ?: 0.0, signed = true), Modifier.weight(1f))
                SnowStat("Nullgradgrenze", snow.freezingLevelM?.let { "${it.roundToInt()} m" } ?: "–", Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            SnowSparkline(snow, units, Modifier.fillMaxWidth().height(46.dp))
        }
        Spacer(Modifier.height(8.dp))
        Pill {
            AutoText("Lifte/Pisten: Keine Daten verfügbar • Modellwerte", WType.Caption.copy(color = WColors.TextPrimary, fontSize = 11.5.sp), minSize = 8.sp)
        }
    }
}

@Composable
private fun SnowLine(value: String, unit: String, suffix: String) {
    AutoText(
        buildAnnotatedString {
            withStyle(SpanStyle(fontSize = WType.SnowBigLarge.fontSize, fontWeight = WType.SnowBigLarge.fontWeight)) { append("$value $unit") }
            withStyle(SpanStyle(fontSize = 12.sp, color = WColors.TextSecondary)) { append(" $suffix") }
        },
        WType.SnowBigLarge, minSize = 11.sp,
    )
}

@Composable
private fun SnowStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = WType.Caption)
        Text(value, style = WType.RowBold.copy(fontSize = 14.sp))
    }
}

/** Mini-Verlauf der Schneehöhe im Tal: 7 Tage zurück bis 3 Tage voraus, „Jetzt“ markiert. */
@Composable
private fun SnowSparkline(snow: SnowData, units: Units, modifier: Modifier) {
    val now = System.currentTimeMillis()
    val pts = snow.history.filter { it.time <= now + 3 * 86_400_000L }.filterIndexed { i, _ -> i % 3 == 0 }
    val values = pts.map { (it.depthM ?: 0.0) * 100 }
    if (values.size < 3) return
    val max = values.maxOrNull()?.takeIf { it > 0.5 } ?: 1.0
    val nowIdx = pts.indexOfLast { it.time <= now }
    val animate = LocalAnimationsEnabled.current
    val grow = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(snow.fetchedAt, animate) { if (animate) grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) else grow.snapTo(1f) }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            fun x(i: Int) = w * i / (values.size - 1).toFloat()
            fun y(v: Double) = h - (h * 0.9f * (v / max).toFloat() * grow.value)
            val line = Path()
            values.forEachIndexed { i, v -> if (i == 0) line.moveTo(x(i), y(v)) else line.lineTo(x(i), y(v)) }
            val area = Path().apply { addPath(line); lineTo(w, h); lineTo(0f, h); close() }
            drawPath(area, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x66EAF5FF), Color(0x05EAF5FF))))
            drawPath(line, Color(0xFFEAF5FF), style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
            if (nowIdx in values.indices) {
                val xx = x(nowIdx)
                drawLine(WColors.AccentLight, Offset(xx, 0f), Offset(xx, h), 1.2.dp.toPx())
                drawCircle(WColors.AccentLight, 3.dp.toPx(), Offset(xx, y(values[nowIdx])))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text("vor 7 Tagen", style = WType.Caption)
            Spacer(Modifier.weight(1f))
            Text("jetzt", style = WType.Caption.copy(color = WColors.AccentLight))
            Spacer(Modifier.weight(0.35f))
            Text("+3 Tage", style = WType.Caption)
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Sonne & UV (Sommer-Kachel, erscheint automatisch statt Schnee)
// ------------------------------------------------------------------------------------------------

private fun uvLevel(uv: Double?): Pair<String, Color> = when {
    uv == null -> "keine Angabe" to WColors.TextTertiary
    uv < 3 -> "niedrig" to Color(0xFF6CC474)
    uv < 6 -> "mäßig" to Color(0xFFF0C230)
    uv < 8 -> "hoch" to Color(0xFFF98439)
    uv < 11 -> "sehr hoch" to Color(0xFFF94247)
    else -> "extrem" to Color(0xFFB05BD6)
}

@Composable
private fun SunCard(weather: WeatherData, units: Units, now: Long, onClick: () -> Unit) {
    val hour = currentHour(weather, now)
    val day = today(weather)
    val uv = weather.current?.uvIndex ?: hour?.uvIndex
    val (uvText, uvColor) = uvLevel(uv)
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), onClick = onClick) {
        CardHeader(AppIcons.Sun, "Sonne & UV", action = "Details", onAction = onClick)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("UV-Index", style = WType.Caption)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(uv?.roundToInt()?.toString() ?: "–", style = WType.SnowBigLarge.copy(fontSize = 26.sp))
                    Spacer(Modifier.width(6.dp))
                    Text(uvText, style = WType.Meta.copy(color = uvColor), modifier = Modifier.padding(bottom = 4.dp))
                }
                day?.uvIndexMax?.let { Text("max. heute ${it.roundToInt()}", style = WType.Caption) }
            }
            Column(Modifier.weight(1f)) {
                Text("Sonne", style = WType.Caption)
                Text("↑ ${Fmt.time(day?.sunrise, weather.timezone)}", style = WType.RowBold.copy(fontSize = 14.sp))
                Text("↓ ${Fmt.time(day?.sunset, weather.timezone)}", style = WType.RowBold.copy(fontSize = 14.sp))
            }
            Column(Modifier.weight(1f)) {
                Text("Sonnenstunden", style = WType.Caption)
                Text(day?.sunshineDuration?.let { String.format(java.util.Locale.GERMANY, "%.1f h", it / 3600.0) } ?: "–", style = WType.RowBold.copy(fontSize = 14.sp))
                day?.daylightDuration?.let { Text("Tag: ${String.format(java.util.Locale.GERMANY, "%.1f h", it / 3600.0)}", style = WType.Caption) }
            }
        }
        Spacer(Modifier.height(8.dp))
        ScaleBar(listOf(Color(0xFF6CC474), Color(0xFFF0C230), Color(0xFFF98439), Color(0xFFF94247), Color(0xFFB05BD6)), uv?.let { (it / 11.0).toFloat() })
    }
}

// ------------------------------------------------------------------------------------------------
// Stündliche Vorhersage: Temperaturkurve mit Farbverlauf, Niederschlag (15-Min-Balken), Wind
// ------------------------------------------------------------------------------------------------

@Composable
private fun HourlyCard(weather: WeatherData, ground: GroundData?, units: Units, now: Long, onDetails: () -> Unit) {
    val start = weather.hourly.indexOfLast { it.time <= now }.coerceAtLeast(0)
    val hours = weather.hourly.drop(start).take(24).mapIndexed { i, h ->
        if (i == 0 && weather.current != null) h.copy(
            temperature = weather.current.temperature ?: h.temperature,
            condition = weather.current.condition.takeIf { it != WeatherCondition.UNKNOWN } ?: h.condition,
        ) else h
    }
    val minutely = ground?.minutely.orEmpty()
    val dry = remember(weather.fetchedAt, ground?.fetchedAt, now / 600_000L) { Ground.bestDryWindow(minutely, weather.hourly, now) }
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding)) {
        CardHeader(AppIcons.Clock, "Stündliche Vorhersage", action = "24 Std.", onAction = onDetails)
        Spacer(Modifier.height(8.dp))
        if (hours.isEmpty()) {
            Text("Keine stündlichen Daten verfügbar.", style = WType.Meta)
        } else {
            HourlyStrip(hours, minutely, units, weather.timezone)
            if (dry != null) {
                Spacer(Modifier.height(8.dp))
                Pill {
                    Icon(AppIcons.Sun, null, tint = WColors.Sun, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    AutoText(
                        "Beste Trockenzeit: ${Fmt.time(dry.start, weather.timezone)}–${Fmt.time(dry.end, weather.timezone)}",
                        WType.Pill, minSize = 9.sp,
                    )
                }
            }
        }
    }
}

private fun tempColor(t: Double?): Color = if (t == null) WColors.Curve else scaleColor(WColors.TempScale, ((t + 10.0) / 40.0).toFloat())

@Composable
private fun HourlyStrip(hours: List<HourlyPoint>, minutely: List<MinutePoint>, units: Units, tz: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 6.dp
        val visible = (maxWidth / 64.dp).toInt().coerceIn(5, 7)
        val cellW = (maxWidth - gap * (visible - 1)) / visible
        val cellH = 150.dp
        val total = cellW * hours.size + gap * (hours.size - 1)
        val temps = hours.mapNotNull { it.temperature }
        val tMin = temps.minOrNull() ?: 0.0
        val tMax = temps.maxOrNull() ?: 0.0
        // Kurvenbereich 52 dp (wärmster Wert) bis 66 dp (kältester Wert) ab Zellenoberkante
        fun pointY(t: Double?): Dp {
            if (t == null || tMax - tMin < 0.01) return 59.dp
            val f = ((t - tMin) / (tMax - tMin)).toFloat()
            return 66.dp - (14.dp * f)
        }
        val animate = LocalAnimationsEnabled.current
        val draw = remember { Animatable(if (animate) 0f else 1f) }
        LaunchedEffect(hours.firstOrNull()?.time, animate) {
            if (animate) {
                draw.snapTo(0f)
                draw.animateTo(1f, tween(1100, delayMillis = 200, easing = FastOutSlowInEasing))
            } else draw.snapTo(1f)
        }
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Box(Modifier.width(total).height(cellH)) {
                hours.forEachIndexed { i, h ->
                    val x = (cellW + gap) * i
                    val isNow = i == 0
                    Box(
                        Modifier.offset(x = x).width(cellW).height(cellH).clip(WDims.CellShape)
                            .background(if (isNow) WColors.CellNowFill else WColors.CellFill.copy(alpha = 0.45f))
                            .border(if (isNow) 1.5.dp else 1.dp, if (isNow) WColors.AccentLight.copy(alpha = 0.8f) else WColors.CellBorder.copy(alpha = 0.6f), WDims.CellShape),
                    ) {
                        AutoText(
                            if (isNow) "Jetzt" else Fmt.time(h.time, tz),
                            WType.CellTimeLarge.copy(
                                color = if (isNow) WColors.TextPrimary else WColors.TextSecondary,
                                fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            Modifier.fillMaxWidth().offset(y = 8.dp), minSize = 9.sp, textAlign = TextAlign.Center,
                        )
                        AutoText(
                            units.tempSigned(h.temperature), WType.CellTempLarge,
                            Modifier.fillMaxWidth().offset(y = pointY(h.temperature) - 30.dp), minSize = 10.sp, textAlign = TextAlign.Center,
                        )
                        Row(
                            Modifier.fillMaxWidth().offset(y = 78.dp),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WeatherGlyph(h.condition, h.isDay, 17.dp)
                            Spacer(Modifier.width(3.dp))
                            AutoText(
                                h.precipitationProbability?.let { "${it.roundToInt()}%" } ?: units.precipitation(h.precipitation).replace(" mm", ""),
                                WType.CellSmallLarge, minSize = 8.sp,
                            )
                        }
                        // Windpfeil (zeigt, wohin der Wind weht) + Geschwindigkeit
                        Row(
                            Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            h.windDirection?.let { d ->
                                Icon(AppIcons.ArrowUp, Geo.compass(d), tint = WColors.TextSecondary, modifier = Modifier.size(13.dp).rotate((d + 180.0).toFloat()))
                                Spacer(Modifier.width(2.dp))
                            }
                            AutoText(units.windSpeed(h.windSpeed).substringBefore(' '), WType.Caption.copy(color = WColors.TextSecondary, fontSize = 11.sp), minSize = 8.sp)
                        }
                    }
                }
                // Niederschlagsbalken (15-Minuten-Werte, sonst Wahrscheinlichkeit) + Temperaturkurve
                Canvas(Modifier.width(total).height(cellH)) {
                    val progress = draw.value
                    val barBottom = 120.dp.toPx()
                    val barMax = 14.dp.toPx()
                    hours.forEachIndexed { i, h ->
                        val cellX = ((cellW + gap) * i).toPx()
                        val cw = cellW.toPx()
                        val quarter = minutely.filter { it.time >= h.time && it.time < h.time + 3_600_000L }
                        if (quarter.size >= 3) {
                            val bw = cw * 0.13f
                            val span = cw * 0.66f
                            quarter.take(4).forEachIndexed { q, m ->
                                val v = ((m.precipitation ?: 0.0) / 0.6).toFloat().coerceIn(0f, 1f)
                                val bx = cellX + cw * 0.17f + span * q / 3f - bw / 2 + bw / 2
                                val bh = if (v > 0.01f) (barMax * v * progress).coerceAtLeast(2.dp.toPx()) else 1.5.dp.toPx()
                                drawRoundRect(
                                    if (v > 0.01f) WColors.Drop.copy(alpha = 0.45f + 0.5f * v) else WColors.Track,
                                    topLeft = Offset(bx, barBottom - bh), size = Size(bw, bh),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx()),
                                )
                            }
                        } else {
                            val prob = ((h.precipitationProbability ?: if ((h.precipitation ?: 0.0) > 0.05) 100.0 else 0.0) / 100.0).toFloat()
                            val bw = cw * 0.4f
                            val bh = if (prob > 0.02f) (barMax * prob * progress).coerceAtLeast(2.dp.toPx()) else 1.5.dp.toPx()
                            drawRoundRect(
                                if (prob > 0.02f) WColors.Drop.copy(alpha = 0.35f + 0.5f * prob) else WColors.Track,
                                topLeft = Offset(cellX + cw / 2 - bw / 2, barBottom - bh), size = Size(bw, bh),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                            )
                        }
                    }
                    val pts = hours.mapIndexed { i, h -> Offset(((cellW + gap) * i + cellW / 2).toPx(), pointY(h.temperature).toPx()) }
                    if (pts.size >= 2) {
                        val path = Path()
                        pts.forEachIndexed { i, p ->
                            if (i == 0) path.moveTo(p.x, p.y) else {
                                val prev = pts[i - 1]
                                val mx = (prev.x + p.x) / 2
                                path.cubicTo(mx, prev.y, mx, p.y, p.x, p.y)
                            }
                        }
                        val brush = Brush.horizontalGradient(hours.map { tempColor(it.temperature) }, startX = pts.first().x, endX = pts.last().x)
                        val toDraw = if (progress >= 0.999f) path else Path().also { partial ->
                            val measure = PathMeasure()
                            measure.setPath(path, false)
                            measure.getSegment(0f, measure.length * progress, partial, true)
                        }
                        drawPath(toDraw, brush, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round), alpha = 0.22f)
                        drawPath(toDraw, brush, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round))
                    }
                    pts.firstOrNull()?.let { p ->
                        drawCircle(WColors.CurvePoint.copy(alpha = 0.3f), 8.dp.toPx(), p)
                        drawCircle(WColors.CurvePoint, 5.dp.toPx(), p)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Boden & Pollen
// ------------------------------------------------------------------------------------------------

fun pollenAdvice(level: PollenLevel?): String = when (level) {
    null -> "Keine Angabe"
    PollenLevel.NONE, PollenLevel.NONE_LOW -> "Belastung heute sehr niedrig • Ideal für Outdoor"
    PollenLevel.LOW -> "Geringe Belastung • Empfindliche merken evtl. etwas"
    PollenLevel.LOW_MEDIUM, PollenLevel.MEDIUM -> "Mäßige Belastung • Allergiker vorsichtig"
    PollenLevel.MEDIUM_HIGH, PollenLevel.HIGH -> "Hohe Belastung • Aufenthalt im Freien reduzieren"
}

fun pollenColor(level: PollenLevel?): Color =
    if (level == null) WColors.TextTertiary else scaleColor(WColors.PollenScale, (level.appIndex / 10.0).toFloat())

@Composable
private fun GroundPollenCard(state: DashboardState, units: Units, now: Long, onPollen: () -> Unit) {
    val pollen: PollenData? = state.pollen.data
    val src = when {
        pollen == null -> null
        pollen.scale == PollenScale.DWD_INDEX -> "DWD"
        else -> "CAMS"
    }
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding)) {
        CardHeader(AppIcons.Sprout, "Boden & Pollen" + (src?.let { " ($it)" } ?: ""))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoilBox(state, units, now, Modifier.weight(1f).fillMaxHeight())
            PollenBox(state, pollen, Modifier.weight(1f).fillMaxHeight(), onPollen)
        }
    }
}

@Composable
private fun InfoBox(bg: Color, border: Color, modifier: Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.clip(shape).background(bg).border(1.dp, border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 9.dp),
    ) { content() }
}

@Composable
private fun SoilBox(state: DashboardState, units: Units, now: Long, modifier: Modifier) {
    val soil = state.ground.data?.soilAt(now)
    InfoBox(Color(0x33325A82), Color(0x664C7398), modifier) {
        val t0 = soil?.temp0
        if (soil == null || t0 == null) {
            Text("Boden", style = WType.Meta)
            Text(if (state.ground.loading) "Lade Bodendaten …" else "Keine Bodendaten verfügbar", style = WType.Body)
            return@InfoBox
        }
        val frozen = t0 < 0.0
        Text(if (frozen) "Bodenfrost:" else "Bodentemperatur:", style = WType.Meta.copy(fontSize = 12.sp))
        AutoText(
            "${units.tempSignedUnit(t0)} (0 cm)",
            WType.RowBold.copy(fontSize = 18.sp, lineHeight = 23.sp, color = if (frozen) WColors.LowBlue else WColors.TextPrimary),
            minSize = 12.sp,
        )
        val depth = Ground.frostDepthCm(soil)
        val lines = buildList {
            if (frozen && depth != null) add(if (depth >= 54.0) "Frosttiefe: über 50 cm" else "Frosttiefe: ca. ${depth.roundToInt().coerceAtLeast(1)} cm")
            else add("Kein Bodenfrost")
            soil.moisture0to1?.let { m ->
                add("Bodenfeuchte: ${(m * 100).roundToInt()} Vol.-%" + (Ground.moistureLabel(m)?.let { " ($it)" } ?: ""))
            }
        }
        lines.forEach { Text("• $it", style = WType.Body.copy(fontSize = 12.5.sp, lineHeight = 16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis) }
        Spacer(Modifier.height(2.dp))
        Text("Modellwerte (Open-Meteo)", style = WType.Caption.copy(fontSize = 9.5.sp))
    }
}

@Composable
private fun PollenBox(state: DashboardState, pollen: PollenData?, modifier: Modifier, onClick: () -> Unit) {
    InfoBox(Color(0x332E6B47), Color(0x6645A06A), modifier, onClick) {
        Text("Pollenbelastung:", style = WType.Meta.copy(fontSize = 12.sp))
        val day = pollen?.today
        if (pollen == null || day == null) {
            Text(
                when {
                    state.pollen.loading -> "Lade Pollendaten …"
                    else -> state.pollen.error ?: "Keine Pollendaten verfügbar"
                },
                style = WType.Body, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            return@InfoBox
        }
        val max = day.maxLevel
        val index = max?.appIndex ?: 0.0
        AutoText(
            "${(max?.shortLabel ?: "Keine").uppercase(Locale.GERMANY)} (${String.format(Locale.GERMANY, "%.1f", index)} / 10)",
            WType.PollenLevel.copy(color = pollenColor(max), fontSize = 17.sp, lineHeight = 23.sp), minSize = 11.sp,
        )
        val strongest = day.entries.filter { (it.level?.dwdValue ?: 0.0) > 0 }.maxByOrNull { it.level?.dwdValue ?: 0.0 }
        Text(
            "• " + if (strongest != null) "Stärkste: ${strongest.type.label} (${strongest.level?.shortLabel?.lowercase(Locale.GERMANY)})" else "Derzeit kein Pollenflug",
            style = WType.Body.copy(fontSize = 12.5.sp, lineHeight = 16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        pollen.days.getOrNull(1)?.let { tomorrow ->
            Text("• Morgen: ${tomorrow.maxLevel?.shortLabel ?: "k. A."}", style = WType.Body.copy(fontSize = 12.5.sp, lineHeight = 16.sp), maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        ScaleBar(WColors.PollenScale, (index / 10.0).toFloat(), height = 5.dp)
    }
}

// ------------------------------------------------------------------------------------------------
// 7-Tage-Trend
// ------------------------------------------------------------------------------------------------

@Composable
private fun DailyCard(weather: WeatherData, place: Place, units: Units, onDetails: () -> Unit, onDay: (String) -> Unit) {
    val days = weather.daily.take(7)
    val terrain = Ground.terrain(place.elevation ?: weather.elevation)
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), onClick = onDetails) {
        CardHeader(AppIcons.Calendar, "${days.size}-Tage-Trend" + (terrain?.let { " ($it)" } ?: ""), action = "Details", onAction = onDetails)
        Spacer(Modifier.height(4.dp))
        val gMin = days.mapNotNull { it.tempMin }.minOrNull() ?: 0.0
        val gMax = days.mapNotNull { it.tempMax }.maxOrNull() ?: 1.0
        val animate = LocalAnimationsEnabled.current
        val grow = remember { Animatable(if (animate) 0f else 1f) }
        LaunchedEffect(days.firstOrNull()?.date, animate) {
            if (animate) grow.animateTo(1f, tween(900, delayMillis = 350, easing = FastOutSlowInEasing)) else grow.snapTo(1f)
        }
        days.forEachIndexed { i, d ->
            if (i > 0) ThinDivider()
            val isToday = i == 0 && Fmt.weekdayShort(d.date, weather.timezone) == "Heute"
            Row(
                Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(6.dp)).clickable { onDay(d.date) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AutoText(Fmt.weekdayShort(d.date, weather.timezone), (if (isToday) WType.RowBold else WType.Row).copy(fontSize = 14.sp), Modifier.width(50.dp), minSize = 10.sp)
                WeatherGlyph(d.condition, true, 18.dp)
                Spacer(Modifier.width(8.dp))
                AutoText(d.condition.shortLabel, WType.Row.copy(fontSize = 14.sp), Modifier.weight(1f), minSize = 9.5.sp)
                AutoText(units.tempSigned(d.tempMin), WType.RowBold.copy(color = WColors.LowTempText, fontSize = 14.sp), Modifier.width(36.dp), minSize = 9.sp, textAlign = TextAlign.End)
                Spacer(Modifier.width(8.dp))
                TempRangeBar(
                    d.tempMin, d.tempMax, gMin, gMax, Modifier.width(92.dp),
                    current = if (isToday) weather.current?.temperature else null,
                    progress = ((grow.value * 1.4f) - i * 0.06f).coerceIn(0f, 1f),
                )
                Spacer(Modifier.width(8.dp))
                val hi = d.tempMax
                AutoText(
                    units.tempSigned(hi),
                    WType.RowBold.copy(fontSize = 14.sp, color = if ((hi ?: 1.0) <= 0.0) WColors.TextSecondary else Color(0xFFF7C66B)),
                    Modifier.width(36.dp), minSize = 9.sp, textAlign = TextAlign.End,
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// UV, Luftqualität, Luftdruck, Sichtweite
// ------------------------------------------------------------------------------------------------

@Composable
private fun DetailStrip(weather: WeatherData, state: DashboardState, units: Units, now: Long, onMore: () -> Unit, onUv: () -> Unit, onAir: () -> Unit) {
    val cur = weather.current
    val hour = currentHour(weather, now)
    val aqi = state.air.data?.current?.europeanAqi
    val level = EaqiLevel.of(aqi)
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), padding = PaddingValues(horizontal = 8.dp, vertical = 9.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val uv = cur?.uvIndex ?: hour?.uvIndex
            StripItem(AppIcons.Sun, WColors.Sun, if (uv != null) "UV ${uv.roundToInt()}" else "UV: k. A.", Modifier.weight(0.8f), onUv)
            VerticalDivider()
            StripItem(
                AppIcons.Leaf, level?.let { Color(it.colorArgb) } ?: WColors.Leaf,
                if (aqi != null) "${aqi.roundToInt()} (${level?.label ?: ""})" else "LQI: –",
                Modifier.weight(1.15f), onAir,
            )
            VerticalDivider()
            val p = cur?.pressure ?: hour?.pressure
            StripItem(AppIcons.Forecast, WColors.AccentLight, if (p != null) "${p.roundToInt()} hPa" else "– hPa", Modifier.weight(1f), onMore)
            VerticalDivider()
            val vis = cur?.visibility
            StripItem(AppIcons.Air, WColors.TextSecondary, if (vis != null) "Sicht ${(vis / 1000).roundToInt()} km" else "Sicht –", Modifier.weight(1f), onMore)
        }
    }
}

@Composable
private fun SourceFooter(weather: WeatherData, state: DashboardState) {
    Column(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding + 4.dp)) {
        val lines = buildList {
            add(weather.attribution)
            state.pollen.data?.let { add(it.attribution) }
            state.air.data?.let { add(it.attribution) }
            state.ground.data?.let { add(it.attribution) }
            if (state.alerts.data?.supported == true) add("Warnungen: Deutscher Wetterdienst")
            add("Karte: © OpenFreeMap © OpenMapTiles, Daten © OpenStreetMap-Mitwirkende")
        }
        lines.forEach { Text(it, style = WType.Caption) }
    }
}
