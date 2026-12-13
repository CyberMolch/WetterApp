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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.launch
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
fun SnowScreen(vm: MainViewModel, onBack: (() -> Unit)? = null) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val place = state.place
    val snow = state.snow.data
    val selected by vm.skiArea.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SkiArea>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var selectedSnow by remember { mutableStateOf<SnowData?>(null) }
    var selectedError by remember { mutableStateOf<String?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    // Kein automatisches Laden mehr: Suche nur auf Knopfdruck (nach Name oder optional im Umkreis).
    fun searchByName() {
        if (query.trim().length < 2) { searchError = "Bitte mindestens 2 Zeichen eingeben."; return }
        keyboard?.hide()
        scope.launch {
            searching = true; searchError = null
            vm.container.weather.searchSkiAreas(query)
                .onSuccess { results = it; if (it.isEmpty()) searchError = "Nichts gefunden. Versuche den Namen des Skigebiets, Ortes oder Berges." }
                .onFailure { searchError = it.message ?: "Suche fehlgeschlagen." }
            searching = false
        }
    }
    fun searchNearby() {
        val p = place ?: return
        scope.launch {
            searching = true; searchError = null
            vm.container.weather.skiAreas(p)
                .onSuccess { results = it; if (it.isEmpty()) searchError = "Keine Skigebiete im Umkreis von 40 km gefunden." }
                .onFailure { searchError = "Umkreissuche nicht erreichbar (OpenStreetMap). Bitte nach Namen suchen." }
            searching = false
        }
    }

    LaunchedEffect(selected?.id) {
        selectedSnow = null
        selectedError = null
        val a = selected ?: return@LaunchedEffect
        vm.container.weather.snowAt(a).onSuccess { selectedSnow = it }.onFailure { selectedError = it.message }
    }

    SubScreen(title = "Schnee & Wintersport", subtitle = place?.title, onBack = onBack) {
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
        item { SectionTitle("Mein Skigebiet / Berg") }
        item {
            ScreenCard {
                val sel = selected
                if (sel == null) {
                    Text(
                        "Noch kein Skigebiet gewählt. Suche dein Skigebiet oder einen Berg per Name. Es wird dann hier " +
                            "und auf der Startseite als „Berg“-Wert verwendet.",
                        style = WType.Meta,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MountainArt(Modifier.width(40.dp).height(34.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(sel.name, style = WType.Title)
                            sel.subtitle?.let { Text(it, style = WType.Caption) }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val sd = selectedSnow
                    when {
                        selectedError != null -> Text(selectedError!!, style = WType.Meta)
                        sd == null -> LoadingBox()
                        else -> {
                            InfoRow("Schneehöhe (Modell, ${sd.valleyElevation?.roundToInt() ?: "–"} m)", units.snowCm(sd.valleyDepthCm))
                            InfoRow("Neuschnee letzte 24 h", units.snowCm(sd.newSnow24hCm))
                            InfoRow("Erwarteter Neuschnee 72 h", units.snowCm(sd.expectedSnow72hCm))
                        }
                    }
                    ThinDivider()
                    InfoRow("Pistenstatus", NO_DATA, valueColor = WColors.TextTertiary)
                    InfoRow("Geöffnete Lifte", NO_DATA, valueColor = WColors.TextTertiary)
                    InfoRow("Loipenstatus", NO_DATA, valueColor = WColors.TextTertiary)
                    InfoRow("Schneequalität", NO_DATA, valueColor = WColors.TextTertiary)
                    Text(
                        "Für Pisten-, Lift- und Loipenstatus gibt es keine kostenlose, frei nutzbare Datenquelle. " +
                            "Die WetterApp zeigt deshalb keine geschätzten Werte an.",
                        style = WType.Caption,
                    )
                    Row {
                        TextButton(onClick = { showSearch = !showSearch }) { Text("Ändern", color = WColors.AccentLight) }
                        TextButton(onClick = { vm.setSkiArea(null); results = null }) { Text("Entfernen", color = WColors.HighRed) }
                    }
                }
                if (sel == null || showSearch) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = query, onValueChange = { query = it; searchError = null },
                        label = { Text("Skigebiet, Ort oder Berg") },
                        placeholder = { Text("z. B. Fichtelberg, Winterberg, Garmisch-Classic") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { searchByName() }),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = WColors.Accent, unfocusedBorderColor = WColors.CardBorder),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { searchByName() }, enabled = !searching,
                            colors = ButtonDefaults.buttonColors(containerColor = WColors.Accent),
                        ) { Text("Suchen") }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { searchNearby() }, enabled = !searching) {
                            Text("In der Nähe suchen", color = WColors.AccentLight)
                        }
                    }
                    if (searching) LoadingBox(text = "Suche … (max. 20 Sekunden)")
                    searchError?.let { Text(it, style = WType.Meta.copy(color = WColors.Sun)) }
                    results?.take(15)?.forEachIndexed { i, a ->
                        if (i > 0) ThinDivider()
                        NavRow(
                            a.name,
                            value = if (a.distanceKm > 0) "${a.distanceKm.roundToInt()} km" else null,
                            subtitle = a.subtitle,
                            icon = AppIcons.Mountain,
                        ) {
                            vm.setSkiArea(a)
                            results = null
                            showSearch = false
                            query = ""
                        }
                    }
                    Text("Suche: OpenStreetMap Nominatim, Umkreis: Overpass-API • © OpenStreetMap-Mitwirkende (ODbL)", style = WType.Caption)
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
