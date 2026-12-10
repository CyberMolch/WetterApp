package de.wetterapp.mobile.ui.snow

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.domain.Fmt
import de.wetterapp.mobile.domain.SkiArea
import de.wetterapp.mobile.domain.SnowData
import de.wetterapp.mobile.domain.Units
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.ChartSeries
import de.wetterapp.mobile.ui.components.InfoRow
import de.wetterapp.mobile.ui.components.LineChart
import de.wetterapp.mobile.ui.components.LoadingBox
import de.wetterapp.mobile.ui.components.MessageCard
import de.wetterapp.mobile.ui.components.MountainArt
import de.wetterapp.mobile.ui.components.NavRow
import de.wetterapp.mobile.ui.components.ScreenCard
import de.wetterapp.mobile.ui.components.SectionTitle
import de.wetterapp.mobile.ui.components.SubScreen
import de.wetterapp.mobile.ui.components.ThinDivider
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WType
import java.time.Instant
import kotlin.math.roundToInt

private const val NO_DATA = "Keine Daten verfügbar"

@Composable
fun SnowScreen(vm: MainViewModel) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val place = state.place
    val snow = state.snow.data
    var areas by remember { mutableStateOf<List<SkiArea>?>(null) }
    var areasError by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<SkiArea?>(null) }
    var selectedSnow by remember { mutableStateOf<SnowData?>(null) }
    var selectedError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(place?.id) {
        areas = null
        areasError = null
        selected = null
        if (place != null) {
            vm.container.weather.skiAreas(place)
                .onSuccess { areas = it }
                .onFailure { areasError = "Skigebietssuche nicht erreichbar (OpenStreetMap/Overpass)." }
        }
    }
    LaunchedEffect(selected) {
        selectedSnow = null
        selectedError = null
        val a = selected ?: return@LaunchedEffect
        vm.container.weather.snowAt(a).onSuccess { selectedSnow = it }.onFailure { selectedError = it.message }
    }

    SubScreen(title = "Schnee & Wintersport", subtitle = place?.title, onBack = null) {
        if (place == null) {
            item { MessageCard("Bitte zuerst einen Ort wählen.") }
            return@SubScreen
        }
        if (snow == null) {
            item {
                if (state.snow.loading || state.snow.error == null) LoadingBox()
                else MessageCard(state.snow.error ?: NO_DATA, actionLabel = "Erneut", onAction = { vm.refresh(true) })
            }
        } else {
            item { SnowSummary(snow, units) }
            item { SnowCharts(snow, units) }
        }
        item { SectionTitle("Skigebiete in der Nähe") }
        item {
            ScreenCard {
                OutlinedTextField(
                    value = filter, onValueChange = { filter = it },
                    label = { Text("Skigebiet suchen") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = WColors.Accent, unfocusedBorderColor = WColors.CardBorder),
                )
                Spacer(Modifier.height(6.dp))
                val list = areas
                when {
                    areasError != null -> Text(areasError!!, style = WType.Meta)
                    list == null -> LoadingBox(text = "Suche Skigebiete im Umkreis von 80 km …")
                    list.isEmpty() -> Text("Keine Skigebiete im Umkreis von 80 km gefunden.", style = WType.Meta)
                    else -> {
                        val shown = list.filter { filter.isBlank() || it.name.contains(filter.trim(), ignoreCase = true) }.take(25)
                        if (shown.isEmpty()) Text("Kein Treffer für „$filter“.", style = WType.Meta)
                        shown.forEachIndexed { i, a ->
                            if (i > 0) ThinDivider()
                            NavRow(a.name, value = "${a.distanceKm.roundToInt()} km", icon = AppIcons.Mountain) { selected = a }
                        }
                    }
                }
                Text("Skigebiete: © OpenStreetMap-Mitwirkende (ODbL), Abfrage über Overpass-API", style = WType.Caption)
            }
        }
        selected?.let { a ->
            item { SectionTitle(a.name) }
            item {
                ScreenCard {
                    val s = selectedSnow
                    when {
                        selectedError != null -> Text(selectedError!!, style = WType.Meta)
                        s == null -> LoadingBox()
                        else -> {
                            InfoRow("Schneehöhe (Modell, ${s.valleyElevation?.roundToInt() ?: "–"} m)", units.snowCm(s.valleyDepthCm))
                            InfoRow("Neuschnee letzte 24 h", units.snowCm(s.newSnow24hCm))
                            InfoRow("Erwarteter Neuschnee 72 h", units.snowCm(s.expectedSnow72hCm))
                        }
                    }
                    ThinDivider()
                    InfoRow("Pistenstatus", NO_DATA, valueColor = WColors.TextTertiary)
                    InfoRow("Geöffnete Lifte", NO_DATA, valueColor = WColors.TextTertiary)
                    InfoRow("Loipenstatus", NO_DATA, valueColor = WColors.TextTertiary)
                    InfoRow("Schneequalität", NO_DATA, valueColor = WColors.TextTertiary)
                    Text(
                        "Für Pisten-, Lift- und Loipenstatus gibt es keine kostenlose, frei nutzbare Datenquelle. " +
                            "Die WetterApp zeigt deshalb keine geschätzten Werte an." + (a.website?.let { " Infos: $it" } ?: ""),
                        style = WType.Caption,
                    )
                }
            }
        }
    }
}

@Composable
private fun SnowSummary(snow: SnowData, units: Units) {
    ScreenCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MountainArt(Modifier.width(64.dp).height(52.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("${units.snowCm(snow.valleyDepthCm)} im Tal", style = WType.SnowBig.copy(fontSize = WType.Title.fontSize))
                if (snow.mountain != null) {
                    Text("${units.snowCm(snow.mountainDepthCm)} am Berg", style = WType.SnowBig.copy(fontSize = WType.Title.fontSize))
                }
                Text("Modellierte Werte (keine Messung)", style = WType.Caption.copy(color = WColors.Sun))
            }
        }
        Spacer(Modifier.height(8.dp))
        ThinDivider()
        InfoRow("Schneehöhe im Tal (${snow.valleyElevation?.roundToInt() ?: "–"} m)", units.snowCm(snow.valleyDepthCm))
        val m = snow.mountain
        if (m != null) InfoRow("Schneehöhe am Berg: ${m.name} (${m.elevation.roundToInt()} m)", units.snowCm(snow.mountainDepthCm))
        else InfoRow("Schneehöhe am Berg", NO_DATA, valueColor = WColors.TextTertiary)
        InfoRow("Neuschnee letzte 24 h", units.snowCm(snow.newSnow24hCm))
        InfoRow("Erwarteter Neuschnee 24 h", units.snowCm(snow.expectedSnow24hCm))
        InfoRow("Erwarteter Neuschnee 72 h", units.snowCm(snow.expectedSnow72hCm))
        InfoRow("Nullgradgrenze (Modell)", snow.freezingLevelM?.let { "${it.roundToInt()} m" } ?: NO_DATA)
        InfoRow(
            "Schneefallgrenze (Schätzung)",
            snow.freezingLevelM?.let { "ca. ${((it - 300).coerceAtLeast(0.0) / 50).roundToInt() * 50} m" } ?: NO_DATA,
        )
        InfoRow("Gemessene Schneehöhe", NO_DATA, valueColor = WColors.TextTertiary)
        Spacer(Modifier.height(4.dp))
        Text(
            "Schneehöhen stammen aus dem Wettermodell (${snow.providerName}) und sind keine Messwerte. " +
                "Schneefallgrenze = Nullgradgrenze − 300 m (Faustregel der App). Stand: ${Fmt.dateTime(snow.fetchedAt, snow.timezone)}.",
            style = WType.Caption,
        )
        Text(snow.attribution, style = WType.Caption)
    }
}

@Composable
private fun SnowCharts(snow: SnowData, units: Units) {
    // 6-stündliche Stützpunkte für eine ruhige Kurve
    val pts = snow.history.filterIndexed { i, _ -> i % 6 == 0 }
    if (pts.size < 3) return
    val now = System.currentTimeMillis()
    val nowIdx = pts.indexOfLast { it.time <= now }.takeIf { it >= 0 }
    val mPts = snow.mountainHistory.filterIndexed { i, _ -> i % 6 == 0 }
    val labels = pts.map { p ->
        val z = Instant.ofEpochMilli(p.time).atZone(Fmt.zone(snow.timezone))
        if (z.hour < 6) "${z.dayOfMonth}." else ""
    }
    val factor = if (units.snow == de.wetterapp.mobile.domain.SnowUnit.INCH) 100.0 / 2.54 else 100.0
    ScreenCard {
        Text("Schneehöhenentwicklung (7 Tage zurück, 7 Tage Prognose, ${units.snow.symbol})", style = WType.CardHeader)
        LineChart(
            series = buildList {
                add(ChartSeries(pts.map { it.depthM?.times(factor) }, WColors.TextPrimary, fill = true, label = "Tal"))
                if (mPts.size == pts.size) add(ChartSeries(mPts.map { it.depthM?.times(factor) }, WColors.AccentLight, label = "Berg"))
            },
            xLabels = labels, labelEvery = 1, nowIndex = nowIdx, yMinOverride = 0.0,
        )
        Spacer(Modifier.height(8.dp))
        Text("Schneefall pro Tag (cm)", style = WType.CardHeader)
        val daily = snow.dailySnowfall
        LineChart(
            series = listOf(ChartSeries(daily.map { 0.0 }, WColors.Track)),
            bars = daily.map { it.value }, barColor = WColors.TextPrimary.copy(alpha = 0.75f),
            xLabels = daily.map { Fmt.dayMonth(it.date).substringBefore(" ") }, labelEvery = 2, height = 100.dp,
            yMinOverride = 0.0, yMaxOverride = (daily.mapNotNull { it.value }.maxOrNull() ?: 1.0).coerceAtLeast(1.0),
            nowIndex = daily.indexOfFirst { it.date == java.time.LocalDate.now(Fmt.zone(snow.timezone)).toString() }.takeIf { it >= 0 },
        )
    }
}
