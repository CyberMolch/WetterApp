package de.wetterapp.mobile.ui.details

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.domain.AlertSeverity
import de.wetterapp.mobile.domain.Astronomy
import de.wetterapp.mobile.domain.EaqiLevel
import de.wetterapp.mobile.domain.Fmt
import de.wetterapp.mobile.domain.WeatherAlert
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.ChartSeries
import de.wetterapp.mobile.ui.components.ChoiceDialog
import de.wetterapp.mobile.ui.components.InfoRow
import de.wetterapp.mobile.ui.components.LineChart
import de.wetterapp.mobile.ui.components.LoadingBox
import de.wetterapp.mobile.ui.components.MessageCard
import de.wetterapp.mobile.ui.components.NavRow
import de.wetterapp.mobile.ui.components.ScaleBar
import de.wetterapp.mobile.ui.components.ScreenCard
import de.wetterapp.mobile.ui.components.SectionTitle
import de.wetterapp.mobile.ui.components.SubScreen
import de.wetterapp.mobile.ui.components.SwitchRow
import de.wetterapp.mobile.ui.components.ThinDivider
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WType
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ------------------------------------------------------------------------------------------------
// Luftqualität
// ------------------------------------------------------------------------------------------------

@Composable
fun AirQualityScreen(vm: MainViewModel, onBack: () -> Unit) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val air = state.air.data
    SubScreen("Luftqualität", onBack, subtitle = state.place?.title) {
        if (air == null) {
            item {
                if (state.air.loading) LoadingBox()
                else MessageCard(state.air.error ?: "Keine Luftqualitätsdaten verfügbar.", actionLabel = "Erneut", onAction = { vm.refresh(true) })
            }
            return@SubScreen
        }
        val cur = air.current
        val level = EaqiLevel.of(cur?.europeanAqi)
        item {
            ScreenCard {
                Text("Europäischer Luftqualitätsindex (EAQI)", style = WType.Caption)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(cur?.europeanAqi?.roundToInt()?.toString() ?: "–", style = WType.ValueLarge.copy(fontSize = 40.sp))
                    Spacer(Modifier.width(10.dp))
                    Text(level?.label ?: "keine Angabe", style = WType.Condition.copy(color = level?.let { Color(it.colorArgb) } ?: WColors.TextSecondary), modifier = Modifier.padding(bottom = 6.dp))
                }
                ScaleBar(EaqiLevel.entries.map { Color(it.colorArgb) }, ((cur?.europeanAqi ?: 0.0) / 120.0).toFloat())
                Text("0–20 gut • 20–40 akzeptabel • 40–60 mäßig • 60–80 schlecht • 80–100 sehr schlecht • >100 extrem schlecht", style = WType.Caption)
            }
        }
        item { SectionTitle("SCHADSTOFFE (µg/m³)", uppercase = false) }
        item {
            ScreenCard {
                InfoRow("Feinstaub PM2.5", Fmt.number(cur?.pm25, 1))
                InfoRow("Feinstaub PM10", Fmt.number(cur?.pm10, 1))
                InfoRow("Stickstoffdioxid (NO₂)", Fmt.number(cur?.no2, 1))
                InfoRow("Ozon (O₃)", Fmt.number(cur?.o3, 1))
                InfoRow("Schwefeldioxid (SO₂)", Fmt.number(cur?.so2, 1))
                InfoRow("Kohlenmonoxid (CO)", Fmt.number(cur?.co, 0))
                cur?.dust?.let { InfoRow("Saharastaub", Fmt.number(it, 1)) }
            }
        }
        val now = System.currentTimeMillis()
        val past = air.hourly.filter { it.time in (now - 24 * 3_600_000L)..now }
        val future = air.hourly.filter { it.time > now }.take(96)
        if (past.size > 3) {
            item { SectionTitle("Verlauf (letzte 24 Stunden)") }
            item {
                ScreenCard {
                    LineChart(
                        series = listOf(
                            ChartSeries(past.map { it.europeanAqi }, WColors.Leaf, fill = true, label = "EAQI"),
                            ChartSeries(past.map { it.pm25 }, WColors.Sun, label = "PM2.5"),
                            ChartSeries(past.map { it.no2 }, WColors.AccentLight, dashed = true, label = "NO₂"),
                        ),
                        xLabels = past.map { Fmt.time(it.time, air.timezone).take(2) }, labelEvery = 4, yMinOverride = 0.0,
                    )
                }
            }
        }
        if (future.size > 3) {
            item { SectionTitle("Vorhersage (EAQI)") }
            item {
                ScreenCard {
                    LineChart(
                        series = listOf(
                            ChartSeries(future.map { it.europeanAqi }, WColors.Leaf, fill = true, label = "EAQI"),
                            ChartSeries(future.map { it.o3 }, WColors.AccentLight, dashed = true, label = "Ozon"),
                        ),
                        xLabels = future.map { p ->
                            val z = java.time.Instant.ofEpochMilli(p.time).atZone(Fmt.zone(air.timezone))
                            if (z.hour == 0) "${z.dayOfMonth}." else ""
                        },
                        labelEvery = 1, yMinOverride = 0.0,
                    )
                }
            }
        }
        item {
            Text(
                "${air.attribution}. Modellwerte, keine Stationsmessung. Stand: ${Fmt.dateTime(air.fetchedAt, air.timezone)}",
                style = WType.Caption, modifier = Modifier.padding(horizontal = 18.dp),
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Sonne & Mond (lokale Berechnung + Anbieterwerte)
// ------------------------------------------------------------------------------------------------

@Composable
fun AstroScreen(vm: MainViewModel, onBack: () -> Unit) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val place = state.place
    val weather = state.weather.data
    SubScreen("Sonne & Mond", onBack, subtitle = place?.title) {
        if (place == null) {
            item { MessageCard("Bitte zuerst einen Ort wählen.") }
            return@SubScreen
        }
        val tz = weather?.timezone ?: place.timezone
        val zone = Fmt.zone(tz)
        val today = LocalDate.now(zone)
        val noon = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val midnight = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val sun = Astronomy.sunTimes(noon, place.lat, place.lon)
        val day = weather?.daily?.firstOrNull { it.date == today.toString() }
        val sunrise = day?.sunrise ?: sun.sunrise
        val sunset = day?.sunset ?: sun.sunset
        val moon = Astronomy.moonTimes(midnight, place.lat, place.lon)
        val illum = Astronomy.moonIllumination(System.currentTimeMillis())
        val uvNow = weather?.current?.uvIndex ?: weather?.hourly?.lastOrNull { it.time <= System.currentTimeMillis() }?.uvIndex

        item {
            ScreenCard {
                Text("Sonne", style = WType.CardHeader)
                SunArc(sunrise, sunset, Modifier.fillMaxWidth().height(110.dp))
                InfoRow("Sonnenaufgang", Fmt.time(sunrise, tz))
                InfoRow("Sonnenuntergang", Fmt.time(sunset, tz))
                InfoRow(
                    "Tageslänge",
                    when {
                        sun.polarDay -> "Polartag"
                        sun.polarNight -> "Polarnacht"
                        else -> Fmt.duration(day?.daylightDuration ?: sun.daylightMillis?.div(1000.0))
                    },
                )
                InfoRow("Sonnenstunden (Prognose)", day?.sunshineDuration?.let { Fmt.duration(it) } ?: "Keine Daten verfügbar")
                InfoRow("UV-Index aktuell", uvNow?.let { Fmt.number(it, 1) } ?: "Keine Daten verfügbar")
                day?.uvIndexMax?.let { InfoRow("UV-Index max. heute", Fmt.number(it, 1)) }
            }
        }
        item {
            ScreenCard {
                Text("Mond", style = WType.CardHeader)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MoonPhase(illum.phase, Modifier.size(72.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(illum.phaseName, style = WType.Condition)
                        Text("Beleuchtet: ${(illum.fraction * 100).roundToInt()} %", style = WType.Meta)
                    }
                }
                Spacer(Modifier.height(6.dp))
                InfoRow("Mondaufgang", if (moon.alwaysUp) "ganztägig sichtbar" else if (moon.alwaysDown) "kein Aufgang" else Fmt.time(moon.rise, tz))
                InfoRow("Monduntergang", if (moon.alwaysUp || moon.alwaysDown) "–" else Fmt.time(moon.set, tz))
            }
        }
        item { SectionTitle("Nächste Tage") }
        item {
            ScreenCard {
                (0L..6L).forEach { off ->
                    val d = today.plusDays(off)
                    val s = Astronomy.sunTimes(d.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), place.lat, place.lon)
                    val ill = Astronomy.moonIllumination(d.atTime(21, 0).atZone(zone).toInstant().toEpochMilli())
                    if (off > 0) ThinDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Fmt.weekdayShort(d.toString(), tz), style = WType.RowBold, modifier = Modifier.width(52.dp))
                        Text("↑ ${Fmt.time(s.sunrise, tz)}   ↓ ${Fmt.time(s.sunset, tz)}", style = WType.Row, modifier = Modifier.weight(1f))
                        MoonPhase(ill.phase, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${(ill.fraction * 100).roundToInt()}%", style = WType.Caption)
                    }
                }
                Text("Mond- und Sonnenzeiten lokal berechnet (SunCalc-Algorithmus); Sonnenstunden/UV vom Wetteranbieter.", style = WType.Caption)
            }
        }
    }
}

@Composable
private fun SunArc(sunrise: Long?, sunset: Long?, modifier: Modifier) {
    val now = System.currentTimeMillis()
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val r = minOf(w * 0.42f, h * 0.85f)
        val c = Offset(w / 2, h * 0.95f)
        drawArc(
            WColors.Sun.copy(alpha = 0.6f), 180f, 180f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2),
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)), cap = StrokeCap.Round),
        )
        drawLine(WColors.Divider, Offset(0f, c.y), Offset(w, c.y), 2f)
        if (sunrise != null && sunset != null && now in sunrise..sunset) {
            val f = (now - sunrise).toFloat() / (sunset - sunrise)
            val a = PI.toFloat() * (1 - f)
            val p = Offset(c.x + cos(a) * r, c.y - sin(a) * r)
            drawCircle(WColors.Sun.copy(alpha = 0.3f), 14.dp.toPx(), p)
            drawCircle(WColors.Sun, 8.dp.toPx(), p)
        }
    }
}

/** Mondphase als Grafik (0 = Neumond, 0.5 = Vollmond). */
@Composable
private fun MoonPhase(phase: Double, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(Color(0xFF2B3A4E), r, c)
        val lit = Color(0xFFF2F0E6)
        // Beleuchteter Anteil: Ellipse + Halbkreis
        val p = phase % 1.0
        val waxing = p < 0.5
        val k = cos(2 * PI * p).toFloat() // 1 = neu, -1 = voll
        val path = androidx.compose.ui.graphics.Path().apply {
            // Halbkreis auf der beleuchteten Seite
            val rect = androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r)
            arcTo(rect, -90f, if (waxing) 180f else -180f, false)
            // Terminator-Ellipse zurück
            val ex = r * k
            val eRect = androidx.compose.ui.geometry.Rect(c.x - kotlin.math.abs(ex), c.y - r, c.x + kotlin.math.abs(ex), c.y + r)
            val sweep = if (waxing) (if (k > 0) -180f else 180f) else (if (k > 0) 180f else -180f)
            arcTo(eRect, 90f, sweep, false)
            close()
        }
        drawPath(path, lit)
    }
}

// ------------------------------------------------------------------------------------------------
// Unwetterwarnungen
// ------------------------------------------------------------------------------------------------

@Composable
fun WarningsScreen(vm: MainViewModel, onBack: (() -> Unit)?, onSettings: () -> Unit) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var levelDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.setWarningNotifications(granted) }
    }
    val data = state.alerts.data
    val tz = state.weather.data?.timezone ?: state.place?.timezone
    SubScreen("Unwetterwarnungen", onBack, subtitle = data?.regionName ?: state.place?.title) {
        when {
            state.alerts.unsupported -> item {
                MessageCard(state.alerts.error ?: "Für diesen Ort sind keine amtlichen Warnungen verfügbar.")
            }
            data == null -> item {
                if (state.alerts.loading) LoadingBox()
                else MessageCard(state.alerts.error ?: "Warnungen konnten nicht geladen werden.", actionLabel = "Erneut", onAction = { vm.refresh(true) })
            }
            data.alerts.isEmpty() -> item {
                MessageCard("Derzeit keine amtlichen Warnungen für ${data.regionName ?: state.place?.name ?: "diesen Ort"}.", icon = AppIcons.Shield, tint = WColors.Leaf)
            }
            else -> items(data.alerts, key = { it.id }) { a -> AlertCard(a, tz) }
        }
        item { SectionTitle("Benachrichtigungen") }
        item {
            ScreenCard {
                SwitchRow(
                    "Bei neuen Warnungen benachrichtigen",
                    settings.warningNotifications,
                    onChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else vm.updateSettings { it.setWarningNotifications(on) }
                    },
                    subtitle = "Gilt für den gewählten Ort und deine Favoriten",
                )
                NavRow("Ab Warnstufe", value = AlertSeverity.entries.first { it.level == settings.warningMinLevel }.label) { levelDialog = true }
                NavRow("Aktualisierungsintervall", value = if (settings.refreshMinutes <= 0) "manuell" else "${settings.refreshMinutes} Min.", onClick = onSettings)
                Text(
                    "Hinweis: Android führt Hintergrundabrufe akkuschonend gebündelt aus (frühestens alle 15 Minuten, " +
                        "bei Energiesparmodus ggf. deutlich später). Eine sofortige Zustellung kann daher nicht garantiert werden. " +
                        "Für zeitkritische Warnungen nutze zusätzlich offizielle Warn-Apps (z. B. NINA oder DWD WarnWetter).",
                    style = WType.Caption,
                )
            }
        }
        item {
            Text("Quelle: Deutscher Wetterdienst (amtliche Warnungen), bereitgestellt über brightsky.dev", style = WType.Caption, modifier = Modifier.padding(horizontal = 18.dp))
        }
    }
    if (levelDialog) {
        ChoiceDialog(
            title = "Benachrichtigen ab",
            options = listOf(1, 2, 3, 4),
            selected = settings.warningMinLevel,
            label = { lvl -> "Stufe $lvl – ${AlertSeverity.entries.first { it.level == lvl }.label}" },
            onSelect = { lvl -> vm.updateSettings { it.setWarningMinLevel(lvl) } },
            onDismiss = { levelDialog = false },
        )
    }
}

@Composable
private fun AlertCard(a: WeatherAlert, tz: String?) {
    val color = WColors.WarningColors[a.severity.level] ?: WColors.HighRed
    ScreenCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).height(40.dp).clip(RoundedCornerShape(3.dp)).background(color))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(a.event, style = WType.Title.copy(color = color))
                Text("Stufe ${a.severity.level}: ${a.severity.label}", style = WType.Caption)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(a.headline, style = WType.RowBold)
        Spacer(Modifier.height(4.dp))
        InfoRow("Gültig ab", Fmt.dateTimeShort(a.onset ?: a.effective, tz))
        InfoRow("Gültig bis", a.expires?.let { Fmt.dateTimeShort(it, tz) } ?: "bis auf Widerruf")
        a.region?.let { InfoRow("Region", it) }
        InfoRow("Quelle", a.source)
        ThinDivider()
        Spacer(Modifier.height(6.dp))
        Text(a.description, style = WType.BodyLarge)
        a.instruction?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(6.dp))
            Text("Handlungsempfehlung", style = WType.CardHeader)
            Text(it, style = WType.Body)
        }
    }
}

@Suppress("unused")
private fun Modifier.fillHeight() = this.fillMaxHeight()
