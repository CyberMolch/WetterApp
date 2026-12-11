package de.wetterapp.mobile.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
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
import de.wetterapp.mobile.domain.HourlyPoint
import de.wetterapp.mobile.domain.PollenData
import de.wetterapp.mobile.domain.Seasonal
import de.wetterapp.mobile.domain.PollenLevel
import de.wetterapp.mobile.domain.PollenType
import de.wetterapp.mobile.domain.ProviderOptions
import de.wetterapp.mobile.domain.SnowData
import de.wetterapp.mobile.domain.Units
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WeatherData
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.AutoText
import de.wetterapp.mobile.ui.components.CardHeader
import de.wetterapp.mobile.ui.components.ChoiceDialog
import de.wetterapp.mobile.ui.components.FlowerArt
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
import de.wetterapp.mobile.ui.components.appear
import de.wetterapp.mobile.ui.theme.LocalAnimationsEnabled
import de.wetterapp.mobile.ui.components.scaleColor
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.radar.RadarPreview
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WDims
import de.wetterapp.mobile.ui.theme.WType
import kotlinx.coroutines.delay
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
            item {
                Header(
                    state = state,
                    now = now,
                    online = online,
                    onTitle = onOpenLocations,
                    onSource = { showProviderPicker = true },
                    onSearch = onSearch,
                    onBell = onWarnings,
                )
            }
            val place = state.place
            if (place == null) {
                item {
                    NoPlaceCard(locating = locating, onLocate = onRequestLocation, onSearch = onSearch)
                }
            } else {
                locationMessage?.let { msg ->
                    item { MessageCard(msg, actionLabel = "OK", onAction = { vm.clearLocationMessage() }) }
                }
                val alerts = state.alerts.data?.alerts.orEmpty()
                if (alerts.isNotEmpty()) item { AlertBanner(alerts.size, alerts.first().event, alerts.first().severity.level, alerts.first().expires, place.timezone, onWarnings) }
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
                    if (state.weather.loading || state.weather.error == null) item { LoadingBox(text = "Lade Wetterdaten für ${place.name} …") }
                } else {
                    item { Box(Modifier.appear(0)) { Hero(weather, units, now) } }
                    // Kacheln in der vom Nutzer gewählten Reihenfolge; Schnee/Sonne saisonal (Seasonal).
                    Seasonal.visibleTiles(settings, state.snow.data).forEachIndexed { idx, tile ->
                        val n = idx + 1
                        when (tile) {
                            DashboardTile.HOURLY -> item(key = "hourly") { Box(Modifier.appear(n)) { HourlyCard(weather, units, now, onForecast) } }
                            DashboardTile.RADAR -> item(key = "radar") { Box(Modifier.appear(n)) { RadarCard(state, weather, onRadar) } }
                            DashboardTile.SNOW -> item(key = "snow") {
                                Box(Modifier.appear(n)) {
                                    SnowCard(state.snow.data, state.snow.unsupported || (state.snow.error != null && state.snow.data == null), units, onSnow)
                                }
                            }
                            DashboardTile.SUN -> item(key = "sun") { Box(Modifier.appear(n)) { SunCard(weather, units, now, onAstro) } }
                            DashboardTile.POLLEN -> item(key = "pollen") { Box(Modifier.appear(n)) { PollenCard(state, onPollen) } }
                            DashboardTile.DAILY -> item(key = "daily") { Box(Modifier.appear(n)) { DailyCard(weather, units, onForecast, onDay) } }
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
}

// ------------------------------------------------------------------------------------------------
// Kopfzeile
// ------------------------------------------------------------------------------------------------

@Composable
private fun Header(state: DashboardState, now: Long, online: Boolean, onTitle: () -> Unit, onSource: () -> Unit, onSearch: () -> Unit, onBell: () -> Unit) {
    val place = state.place
    val weather = state.weather.data
    val fetched = state.weather.fetchedAt
    val stale = state.weather.isStale(WeatherRepository.STALE_WEATHER, now)
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 14.dp, bottom = 10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Pin, null, tint = WColors.Pin, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                // Die Unterzeile darf unter den Symbolen durchlaufen, der Titel nicht.
                Row(Modifier.padding(end = 92.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onTitle), verticalAlignment = Alignment.CenterVertically) {
                    AutoText(place?.title ?: "Ort wählen", WType.Title, Modifier.weight(1f, fill = false), minSize = 13.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(AppIcons.ChevronDown, "Ort wechseln", tint = WColors.TextSecondary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(2.dp))
                // Eine Zeile wie in der Vorlage: Standort • Aktualisierung • Quelle ▾ (antippen = Anbieter wählen)
                val sub = buildAnnotatedString {
                    val grey = SpanStyle(color = if (stale || !online) WColors.Sun else WColors.TextTertiary)
                    withStyle(SpanStyle(color = WColors.TextTertiary)) {
                        append(if (place?.isCurrentLocation == true) "Aktueller Standort" else place?.country ?: "Kein Ort")
                        append(" • ")
                    }
                    withStyle(grey) {
                        when {
                            !online -> append("Offline • Stand: " + if (fetched == null) "unbekannt" else Fmt.relative(fetched, now))
                            state.refreshing && fetched == null -> append("Wird geladen …")
                            fetched != null -> append("Aktualisiert ${Fmt.relative(fetched, now)}")
                            else -> append("Noch keine Daten")
                        }
                    }
                    if (weather != null) {
                        withStyle(SpanStyle(color = WColors.TextTertiary)) { append(" • ") }
                        withStyle(SpanStyle(color = WColors.TextSource)) { append("Quelle: ${weather.providerName} (Kostenlos) ▾") }
                    }
                }
                AutoText(
                    sub, WType.Subtitle,
                    Modifier.clip(RoundedCornerShape(4.dp)).clickable(enabled = weather != null, onClick = onSource),
                    minSize = 9.sp,
                )
                if (stale) {
                    Text("Daten veraltet – zum Aktualisieren nach unten ziehen", style = WType.Caption.copy(color = WColors.Sun))
                }
            }
          }
          Row(Modifier.align(Alignment.TopEnd).offset(y = (-11).dp)) {
            IconCircleButton(AppIcons.Search, "Ort suchen", onSearch, size = 42.dp)
            Box {
                IconCircleButton(AppIcons.Bell, "Unwetterwarnungen", onBell, size = 42.dp)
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

@Composable
private fun AlertBanner(count: Int, event: String, level: Int, expires: Long?, tz: String?, onClick: () -> Unit) {
    val color = WColors.WarningColors[level] ?: WColors.HighRed
    Row(
        Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding).clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.16f)).border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Warning, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        AutoText(
            "Amtliche Warnung: $event" + (expires?.let { " bis ${Fmt.dateTimeShort(it, tz)}" } ?: "") + if (count > 1) " (+${count - 1})" else "",
            WType.Body.copy(fontSize = 12.5.sp), Modifier.weight(1f), minSize = 10.sp,
        )
        Icon(AppIcons.ChevronRight, null, tint = WColors.TextSecondary, modifier = Modifier.size(16.dp))
    }
}

// ------------------------------------------------------------------------------------------------
// Aktuelles Wetter (Hero)
// ------------------------------------------------------------------------------------------------

private fun currentHour(weather: WeatherData, now: Long): HourlyPoint? =
    weather.hourly.lastOrNull { it.time <= now } ?: weather.hourly.firstOrNull()

private fun today(weather: WeatherData): DailyPoint? {
    val d = java.time.LocalDate.now(Fmt.zone(weather.timezone)).toString()
    return weather.daily.firstOrNull { it.date == d } ?: weather.daily.firstOrNull()
}

@Composable
private fun Hero(weather: WeatherData, units: Units, now: Long) {
    val cur = weather.current
    val hour = currentHour(weather, now)
    val day = today(weather)
    val condition = cur?.condition?.takeIf { it != WeatherCondition.UNKNOWN } ?: hour?.condition ?: WeatherCondition.UNKNOWN
    val isDay = cur?.isDay ?: hour?.isDay ?: true
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val artW: Dp = (maxWidth * 0.31f).coerceIn(100.dp, 132.dp)
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            WeatherArt(condition, isDay, Modifier.width(artW).height(artW * 0.86f))
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                val tempText = units.tempPrecise(cur?.temperature ?: hour?.temperature)
                if (LocalAnimationsEnabled.current) {
                    AnimatedContent(
                        targetState = tempText,
                        transitionSpec = {
                            (slideInVertically(tween(380)) { it / 2 } + fadeIn(tween(380))) togetherWith
                                (slideOutVertically(tween(300)) { -it / 2 } + fadeOut(tween(300)))
                        },
                        label = "temp",
                    ) { t -> AutoText(t, WType.Temperature, minSize = 34.sp) }
                } else {
                    AutoText(tempText, WType.Temperature, minSize = 34.sp)
                }
                AutoText(condition.label, WType.Condition, minSize = 12.sp)
                Spacer(Modifier.height(7.dp))
                Pill {
                    Text("▲", style = WType.Pill.copy(color = WColors.HighRed, fontSize = 11.sp))
                    Spacer(Modifier.width(5.dp))
                    AutoText("Höchst: ${units.tempSignedUnit(day?.tempMax)}", WType.Pill, minSize = 9.sp)
                    Text("  •  ", style = WType.Pill.copy(color = WColors.TextTertiary))
                    Text("▼", style = WType.Pill.copy(color = WColors.LowBlue, fontSize = 11.sp))
                    Spacer(Modifier.width(5.dp))
                    AutoText("Tiefst: ${units.tempSignedUnit(day?.tempMin)}", WType.Pill, minSize = 9.sp)
                }
                Spacer(Modifier.height(5.dp))
                val feels = cur?.feelsLike ?: hour?.feelsLike
                val precip = hour?.precipitationProbability
                val parts = buildList {
                    if (feels != null) add("Gefühlt: ${units.tempSignedUnit(feels).removePrefix("+")}")
                    if (precip != null) add("Niederschlag: ${precip.roundToInt()}%")
                    else if (hour?.precipitation != null) add("Niederschlag: ${units.precipitation(hour.precipitation)}")
                }
                AutoText(parts.joinToString("  •  "), WType.Meta, minSize = 9.sp)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Stündliche Vorhersage mit Temperaturkurve (groß: 5 Stunden pro Bildschirmbreite, wischbar)
// ------------------------------------------------------------------------------------------------

@Composable
private fun HourlyCard(weather: WeatherData, units: Units, now: Long, onDetails: () -> Unit) {
    val start = weather.hourly.indexOfLast { it.time <= now }.coerceAtLeast(0)
    val hours = weather.hourly.drop(start).take(24).mapIndexed { i, h ->
        if (i == 0 && weather.current != null) h.copy(
            temperature = weather.current.temperature ?: h.temperature,
            condition = weather.current.condition.takeIf { it != WeatherCondition.UNKNOWN } ?: h.condition,
        ) else h
    }
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), onClick = onDetails) {
        CardHeader(AppIcons.Clock, "Stündliche Vorhersage", action = "Details", onAction = onDetails)
        Spacer(Modifier.height(8.dp))
        if (hours.isEmpty()) {
            Text("Keine stündlichen Daten verfügbar.", style = WType.Meta)
        } else {
            HourlyStrip(hours, units, weather.timezone)
            Spacer(Modifier.height(4.dp))
            AutoText("Wischen für die nächsten 24 Stunden • Balken = Niederschlagswahrscheinlichkeit", WType.Caption, minSize = 8.sp)
        }
    }
}

@Composable
private fun HourlyStrip(hours: List<HourlyPoint>, units: Units, tz: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 6.dp
        val visible = 5
        val cellW = (maxWidth - gap * (visible - 1)) / visible
        val cellH = 120.dp
        val total = cellW * hours.size + gap * (hours.size - 1)
        val temps = hours.mapNotNull { it.temperature }
        val tMin = temps.minOrNull() ?: 0.0
        val tMax = temps.maxOrNull() ?: 0.0
        // Kurvenbereich: 70 dp (wärmster Wert) bis 80 dp (kältester Wert) ab Zellenoberkante.
        fun pointY(t: Double?): Dp {
            if (t == null || tMax - tMin < 0.01) return 75.dp
            val f = ((t - tMin) / (tMax - tMin)).toFloat()
            return 80.dp - (10.dp * f)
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
                            .background(if (isNow) WColors.CellNowFill else WColors.CellFill.copy(alpha = 0.55f))
                            .border(1.dp, if (isNow) WColors.CellNowBorder else WColors.CellBorder.copy(alpha = 0.7f), WDims.CellShape),
                    ) {
                        AutoText(
                            if (isNow) "Jetzt" else Fmt.time(h.time, tz),
                            WType.CellTimeLarge.copy(
                                color = if (isNow) WColors.TextPrimary else WColors.TextSecondary,
                                fontWeight = if (isNow) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
                            ),
                            Modifier.fillMaxWidth().offset(y = 8.dp), minSize = 9.sp, textAlign = TextAlign.Center,
                        )
                        WeatherGlyph(h.condition, h.isDay, 24.dp, Modifier.align(Alignment.TopCenter).offset(y = 27.dp))
                        AutoText(
                            units.tempSigned(h.temperature),
                            WType.CellTempLarge,
                            Modifier.fillMaxWidth().offset(y = pointY(h.temperature) - 23.dp), minSize = 10.sp, textAlign = TextAlign.Center,
                        )
                        Row(
                            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val snowy = (h.snowfall ?: 0.0) > 0.0 || h.condition.isSnowy
                            Icon(if (snowy) AppIcons.Snowflake else AppIcons.Umbrella, null, tint = WColors.Curve, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            AutoText(
                                h.precipitationProbability?.let { "${it.roundToInt()}%" } ?: units.precipitation(h.precipitation).replace(" mm", ""),
                                WType.CellSmallLarge, minSize = 8.sp,
                            )
                        }
                    }
                }
                // Niederschlagsbalken + Temperaturkurve über alle Zellen
                Canvas(Modifier.width(total).height(cellH)) {
                    val progress = draw.value
                    val barBottom = 96.dp.toPx()
                    val barMax = 10.dp.toPx()
                    val barW = (cellW * 0.42f).toPx()
                    hours.forEachIndexed { i, h ->
                        val prob = ((h.precipitationProbability ?: if ((h.precipitation ?: 0.0) > 0.05) 100.0 else 0.0) / 100.0).toFloat()
                        if (prob > 0.02f) {
                            val cx = ((cellW + gap) * i + cellW / 2).toPx()
                            val bh = (barMax * prob * progress).coerceAtLeast(1.5.dp.toPx())
                            drawRoundRect(
                                WColors.Drop.copy(alpha = 0.35f + 0.5f * prob),
                                topLeft = Offset(cx - barW / 2, barBottom - bh), size = androidx.compose.ui.geometry.Size(barW, bh),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                            )
                        }
                    }
                    val path = Path()
                    val pts = hours.mapIndexed { i, h ->
                        val cx = ((cellW + gap) * i + cellW / 2).toPx()
                        Offset(cx, pointY(h.temperature).toPx())
                    }
                    pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
                    if (progress >= 0.999f) {
                        drawPath(path, WColors.Curve, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    } else {
                        val measure = PathMeasure()
                        measure.setPath(path, false)
                        val partial = Path()
                        measure.getSegment(0f, measure.length * progress, partial, true)
                        drawPath(partial, WColors.Curve, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    val reach = (pts.lastOrNull()?.x ?: 0f) * progress + 1f
                    pts.forEach { p ->
                        if (p.x <= reach) {
                            drawCircle(WColors.CurvePoint.copy(alpha = 0.3f), 6.dp.toPx(), p)
                            drawCircle(WColors.CurvePoint, 3.5.dp.toPx(), p)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Radar (volle Breite, animierte Vorschau)
// ------------------------------------------------------------------------------------------------

@Composable
private fun RadarCard(state: DashboardState, weather: WeatherData, onClick: () -> Unit) {
    val place = state.place ?: return
    val snowy = weather.current?.condition?.isSnowy == true || (weather.hourly.firstOrNull { it.time >= System.currentTimeMillis() - 3_600_000 }?.snowfall ?: 0.0) > 0
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding).height(232.dp), onClick = onClick) {
        CardHeader(AppIcons.Broadcast, "Wetterradar (Live)", action = "Vollbild", onAction = onClick)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF26413A))) {
            var frameLabel by remember { mutableStateOf<String?>(null) }
            RadarPreview(place.lat, place.lon, Modifier.fillMaxSize(), onFrame = { frameLabel = it })
            // Die Karte selbst nimmt keine Gesten an – Tippen öffnet das Vollbild-Radar.
            Box(Modifier.matchParentSize().clickable(onClick = onClick))
            Row(
                Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xCC0E1A2B))
                    .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(WColors.Accent), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Play, "Radar öffnen", tint = Color.White, modifier = Modifier.size(13.dp))
                }
                Spacer(Modifier.width(7.dp))
                Text(frameLabel ?: "Radar wird geladen …", style = WType.Caption.copy(color = Color.White, fontSize = 11.5.sp))
            }
            Row(
                Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xCC0E1A2B))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val liveAlpha = if (LocalAnimationsEnabled.current) {
                    rememberInfiniteTransition(label = "live").animateFloat(
                        0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "liveDot",
                    ).value
                } else 1f
                Box(Modifier.size(7.dp).graphicsLayer { alpha = liveAlpha }.clip(CircleShape).background(WColors.LiveRed))
                Spacer(Modifier.width(5.dp))
                Text("Live", style = WType.Caption.copy(color = Color.White, fontSize = 11.5.sp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AutoText((if (snowy) "Schneefallradar" else "Niederschlagsradar") + " • letzte Stunde • Details", WType.Link, Modifier.weight(1f, fill = false), minSize = 8.sp)
            Icon(AppIcons.ArrowRight, null, tint = WColors.TextLink, modifier = Modifier.size(13.dp))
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
// Pollen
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
private fun PollenCard(state: DashboardState, onClick: () -> Unit) {
    val pollen: PollenData? = state.pollen.data
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), onClick = onClick) {
        CardHeader(AppIcons.Tulip, "Pollenvorhersage")
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowerArt(Modifier.width(38.dp).height(48.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val day = pollen?.today
                if (pollen == null || day == null) {
                    AutoText(
                        when {
                            state.pollen.loading -> "Lade Pollendaten …"
                            else -> state.pollen.error ?: "Keine Pollendaten verfügbar"
                        },
                        WType.Meta, minSize = 9.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    ScaleBar(WColors.PollenScale, null)
                } else {
                    val max = day.maxLevel
                    val index = max?.appIndex ?: 0.0
                    AutoText(
                        "${(max?.shortLabel ?: "Keine").uppercase()} (${String.format(java.util.Locale.ROOT, "%.1f", index)} / 10)",
                        WType.PollenLevel.copy(color = pollenColor(max)), minSize = 11.sp,
                    )
                    ScaleBar(WColors.PollenScale, (index / 10.0).toFloat())
                    val shown = listOf(PollenType.ERLE, PollenType.HASEL, PollenType.BIRKE, PollenType.GRAESER)
                        .let { base ->
                            // Arten mit Belastung nach vorn holen, damit Relevantes sichtbar ist.
                            val loaded = day.entries.filter { (it.level?.dwdValue ?: 0.0) > 0 }.map { it.type }
                            (loaded + base).distinct().take(4)
                        }
                    val text = shown.joinToString(" • ") { t ->
                        val e = day.entries.firstOrNull { it.type == t }
                        "${t.label}: ${if (e?.available == true) e.level?.shortLabel ?: "–" else "k. A."}"
                    }
                    AutoText(text, WType.Body.copy(fontSize = 11.5.sp), minSize = 8.5.sp)
                    AutoText(pollenAdvice(max), WType.Meta, minSize = 8.5.sp)
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 7-Tage-Vorhersage
// ------------------------------------------------------------------------------------------------

@Composable
private fun DailyCard(weather: WeatherData, units: Units, onDetails: () -> Unit, onDay: (String) -> Unit) {
    val days = weather.daily.take(7)
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), onClick = onDetails) {
        CardHeader(AppIcons.Calendar, "${days.size}-Tage-Vorhersage", action = "Details", onAction = onDetails)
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
                Modifier.fillMaxWidth().height(24.5.dp).clip(RoundedCornerShape(6.dp)).clickable { onDay(d.date) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AutoText(
                    Fmt.weekdayShort(d.date, weather.timezone),
                    if (isToday) WType.RowBold else WType.Row,
                    Modifier.width(44.dp), minSize = 10.sp,
                )
                WeatherGlyph(d.condition, true, 16.dp)
                Spacer(Modifier.width(8.dp))
                AutoText(d.condition.shortLabel, WType.Row, Modifier.weight(1f), minSize = 9.5.sp)
                AutoText(units.tempSigned(d.tempMin), WType.RowBold.copy(color = WColors.LowTempText), Modifier.width(34.dp), minSize = 9.sp, textAlign = TextAlign.End)
                Spacer(Modifier.width(7.dp))
                TempRangeBar(
                    d.tempMin, d.tempMax, gMin, gMax, Modifier.width(82.dp),
                    current = if (isToday) weather.current?.temperature else null,
                    progress = ((grow.value * 1.4f) - i * 0.06f).coerceIn(0f, 1f),
                )
                Spacer(Modifier.width(7.dp))
                val hi = d.tempMax
                AutoText(
                    units.tempSigned(hi),
                    WType.RowBold.copy(color = if ((hi ?: 1.0) <= 0.0) WColors.TextSecondary else WColors.TextPrimary),
                    Modifier.width(34.dp), minSize = 9.sp, textAlign = TextAlign.End,
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Wind / Feuchte / UV / Luftqualität
// ------------------------------------------------------------------------------------------------

@Composable
private fun DetailStrip(weather: WeatherData, state: DashboardState, units: Units, now: Long, onWind: () -> Unit, onUv: () -> Unit, onAir: () -> Unit) {
    val cur = weather.current
    val hour = currentHour(weather, now)
    val aqi = state.air.data?.current?.europeanAqi
    val level = EaqiLevel.of(aqi)
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), padding = PaddingValues(horizontal = 8.dp, vertical = 9.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StripItem(AppIcons.Wind, WColors.AccentLight, "${units.windSpeed(cur?.windSpeed ?: hour?.windSpeed)} ${Geo.compass(cur?.windDirection ?: hour?.windDirection)}", Modifier.weight(1.25f), onWind)
            VerticalDivider()
            StripItem(AppIcons.Drop, WColors.Drop, Fmt.percent(cur?.humidity ?: hour?.humidity), Modifier.weight(0.85f), onWind)
            VerticalDivider()
            val uv = cur?.uvIndex ?: hour?.uvIndex
            StripItem(AppIcons.Sun, WColors.Sun, if (uv != null) "UV-Index: ${uv.roundToInt()}" else "UV: k. A.", Modifier.weight(1.1f), onUv)
            VerticalDivider()
            StripItem(
                AppIcons.Leaf, level?.let { Color(it.colorArgb) } ?: WColors.Leaf,
                if (aqi != null) "${aqi.roundToInt()} (${level?.label ?: ""})" else "LQI: –",
                Modifier.weight(1.1f), onAir,
            )
        }
    }
}

@Composable
private fun StripItem(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, text: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(5.dp))
        AutoText(text, WType.Strip, minSize = 8.sp)
    }
}

@Composable
private fun SourceFooter(weather: WeatherData, state: DashboardState) {
    Column(Modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding + 4.dp)) {
        val lines = buildList {
            add(weather.attribution)
            state.pollen.data?.let { add(it.attribution) }
            state.air.data?.let { add(it.attribution) }
            if (state.alerts.data?.supported == true) add("Warnungen: Deutscher Wetterdienst")
        }
        lines.forEach { Text(it, style = WType.Caption) }
    }
}
