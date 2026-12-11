package de.wetterapp.mobile.ui.forecast

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.domain.DailyPoint
import de.wetterapp.mobile.domain.Fmt
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.HourlyPoint
import de.wetterapp.mobile.domain.Units
import de.wetterapp.mobile.domain.WeatherData
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.AutoText
import de.wetterapp.mobile.ui.components.ChartSeries
import de.wetterapp.mobile.ui.components.InfoRow
import de.wetterapp.mobile.ui.components.LineChart
import de.wetterapp.mobile.ui.components.LoadingBox
import de.wetterapp.mobile.ui.components.ScreenCard
import de.wetterapp.mobile.ui.components.SectionTitle
import de.wetterapp.mobile.ui.components.SubScreen
import de.wetterapp.mobile.ui.components.TempRangeBar
import de.wetterapp.mobile.ui.components.ThinDivider
import de.wetterapp.mobile.ui.components.WeatherGlyph
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WDims
import de.wetterapp.mobile.ui.theme.WType
import java.time.Instant
import kotlin.math.roundToInt

enum class Range(val label: String, val hours: Int = 0, val days: Int = 0) {
    H24("24 Std.", hours = 24), H48("48 Std.", hours = 48), D7("7 Tage", days = 7), D10("10 Tage", days = 10), D14("14 Tage", days = 14)
}

@Composable
fun ForecastScreen(vm: MainViewModel, onBack: (() -> Unit)?, onDay: (String) -> Unit) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val weather = state.weather.data
    var range by rememberSaveable { mutableStateOf(Range.H24) }
    val now = System.currentTimeMillis()

    SubScreen(
        title = "Wettervorhersage",
        subtitle = state.place?.title?.let { p -> weather?.let { "$p • Quelle: ${it.providerName}" } ?: p },
        onBack = onBack,
    ) {
        if (weather == null) {
            item { LoadingBox() }
            return@SubScreen
        }
        val upcoming = weather.hourly.filter { it.time >= now - 3_600_000 }
        // Nur Zeiträume anbieten, die der Anbieter tatsächlich liefert.
        val available = Range.entries.filter { r ->
            if (r.hours > 0) upcoming.size >= r.hours.coerceAtMost(weather.capabilities.hourlyHours) && upcoming.size >= 12
            else weather.daily.size >= r.days
        }
        val current = if (range in available) range else available.firstOrNull() ?: Range.H24
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = WDims.ScreenPadding), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                available.forEach { r ->
                    val sel = r == current
                    Text(
                        r.label,
                        style = WType.Row.copy(color = if (sel) WColors.TextPrimary else WColors.TextSecondary),
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (sel) WColors.NavSelectedTop else WColors.CardBottom)
                            .border(1.dp, if (sel) WColors.AccentLight else WColors.CardBorderSoft, RoundedCornerShape(50))
                            .clickable { range = r }.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }
        if (current.hours > 0) {
            val hours = upcoming.take(current.hours)
            item { HourlyCharts(hours, units, weather) }
            item { SectionTitle("Stündlich") }
            items(hours, key = { it.time }) { h -> HourRow(h, units, weather.timezone) }
        } else {
            val days = weather.daily.take(current.days)
            item { DailyCharts(days, units, weather) }
            item { SectionTitle("Täglich – zum Öffnen antippen") }
            item {
                ScreenCard {
                    val gMin = days.mapNotNull { it.tempMin }.minOrNull() ?: 0.0
                    val gMax = days.mapNotNull { it.tempMax }.maxOrNull() ?: 1.0
                    days.forEachIndexed { i, d ->
                        if (i > 0) ThinDivider()
                        DayRow(d, units, weather.timezone, gMin, gMax) { onDay(d.date) }
                    }
                }
            }
        }
        if (weather.notes.isNotEmpty()) {
            item {
                Column(Modifier.padding(horizontal = WDims.ScreenPadding + 4.dp)) {
                    weather.notes.forEach { Text("• $it", style = WType.Caption) }
                    Text(weather.attribution, style = WType.Caption)
                }
            }
        }
    }
}

@Composable
private fun HourlyCharts(hours: List<HourlyPoint>, units: Units, weather: WeatherData) {
    val labels = hours.map { Fmt.time(it.time, weather.timezone).take(2) }
    val every = if (hours.size > 30) 6 else 3
    ScreenCard {
        Text("Temperatur & gefühlte Temperatur", style = WType.CardHeader)
        LineChart(
            series = listOf(
                ChartSeries(hours.map { it.temperature?.let(units::tempValue) }, WColors.Curve, fill = true, label = "Temperatur"),
                ChartSeries(hours.map { it.feelsLike?.let(units::tempValue) }, WColors.Sun, dashed = true, label = "Gefühlt"),
            ),
            xLabels = labels, labelEvery = every, valueFormatter = { "${it.roundToInt()}°" },
        )
    }
    ScreenCard {
        Text("Niederschlag (Balken, ${units.precip.symbol}) & Wahrscheinlichkeit (%)", style = WType.CardHeader)
        LineChart(
            series = listOf(ChartSeries(hours.map { it.precipitationProbability }, WColors.AccentLight, label = "Wahrscheinlichkeit")),
            bars = hours.map { it.precipitation },
            xLabels = labels, labelEvery = every, yMinOverride = 0.0, yMaxOverride = 100.0,
            valueFormatter = { "${it.roundToInt()}%" }, height = 120.dp,
        )
        if (weather.capabilities.snowfall && hours.any { (it.snowfall ?: 0.0) > 0 }) {
            Spacer(Modifier.height(8.dp))
            Text("Schneefall (cm)", style = WType.CardHeader)
            LineChart(
                series = listOf(ChartSeries(hours.map { 0.0 }, WColors.Track)),
                bars = hours.map { it.snowfall }, barColor = WColors.TextPrimary.copy(alpha = 0.7f),
                xLabels = labels, labelEvery = every, height = 90.dp,
                yMinOverride = 0.0, yMaxOverride = (hours.mapNotNull { it.snowfall }.maxOrNull() ?: 1.0).coerceAtLeast(1.0),
                valueFormatter = { String.format(java.util.Locale.GERMANY, "%.1f", it) },
            )
        }
    }
    ScreenCard {
        Text("Wind & Böen (${units.wind.symbol})", style = WType.CardHeader)
        LineChart(
            series = listOf(
                ChartSeries(hours.map { it.windSpeed?.let(units::windValue) }, WColors.AccentLight, label = "Wind"),
                ChartSeries(hours.map { it.windGust?.let(units::windValue) }, WColors.HighRed.copy(alpha = 0.8f), dashed = true, label = "Böen"),
            ),
            xLabels = labels, labelEvery = every, height = 120.dp, yMinOverride = 0.0,
        )
    }
    ScreenCard {
        Text("Bewölkung, Luftfeuchtigkeit (%) & Luftdruck", style = WType.CardHeader)
        LineChart(
            series = listOf(
                ChartSeries(hours.map { it.cloudCover }, WColors.TextSecondary, fill = true, label = "Bewölkung"),
                ChartSeries(hours.map { it.humidity }, WColors.Drop, label = "Feuchte"),
            ),
            xLabels = labels, labelEvery = every, height = 110.dp, yMinOverride = 0.0, yMaxOverride = 100.0,
            valueFormatter = { "${it.roundToInt()}%" },
        )
        if (hours.any { it.pressure != null }) {
            Spacer(Modifier.height(6.dp))
            LineChart(
                series = listOf(ChartSeries(hours.map { it.pressure }, WColors.Leaf, label = "Luftdruck hPa")),
                xLabels = labels, labelEvery = every, height = 90.dp,
            )
        }
        if (weather.capabilities.uvIndex && hours.any { it.uvIndex != null }) {
            Spacer(Modifier.height(6.dp))
            LineChart(
                series = listOf(ChartSeries(hours.map { it.uvIndex }, WColors.Sun, fill = true, label = "UV-Index")),
                xLabels = labels, labelEvery = every, height = 80.dp, yMinOverride = 0.0,
                valueFormatter = { String.format(java.util.Locale.GERMANY, "%.0f", it) },
            )
        }
    }
}

@Composable
private fun DailyCharts(days: List<DailyPoint>, units: Units, weather: WeatherData) {
    val labels = days.map { Fmt.weekdayShort(it.date, weather.timezone) }
    ScreenCard {
        Text("Höchst- und Tiefstwerte", style = WType.CardHeader)
        LineChart(
            series = listOf(
                ChartSeries(days.map { it.tempMax?.let(units::tempValue) }, WColors.Sun, label = "Höchst"),
                ChartSeries(days.map { it.tempMin?.let(units::tempValue) }, WColors.LowBlue, label = "Tiefst"),
            ),
            xLabels = labels, labelEvery = 1, valueFormatter = { "${it.roundToInt()}°" },
        )
        Spacer(Modifier.height(6.dp))
        Text("Niederschlagssumme (${units.precip.symbol}) & max. Wahrscheinlichkeit", style = WType.CardHeader)
        LineChart(
            series = listOf(ChartSeries(days.map { it.precipitationProbabilityMax }, WColors.AccentLight, label = "Wahrscheinlichkeit %")),
            bars = days.map { it.precipitationSum }, xLabels = labels, labelEvery = 1, height = 110.dp,
            yMinOverride = 0.0, yMaxOverride = 100.0, valueFormatter = { "${it.roundToInt()}%" },
        )
    }
}

@Composable
private fun HourRow(h: HourlyPoint, units: Units, tz: String) {
    var open by rememberSaveable(h.time) { mutableStateOf(false) }
    ScreenCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(52.dp)) {
                Text(Fmt.time(h.time, tz), style = WType.RowBold)
                Text(Instant.ofEpochMilli(h.time).atZone(Fmt.zone(tz)).let { java.time.format.DateTimeFormatter.ofPattern("EE", Fmt.locale).format(it) }, style = WType.Caption)
            }
            WeatherGlyph(h.condition, h.isDay, 22.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                AutoText(h.condition.label, WType.Row, minSize = 10.sp)
                AutoText(
                    listOfNotNull(
                        h.precipitationProbability?.let { "${it.roundToInt()}%" },
                        h.precipitation?.takeIf { it > 0 }?.let { units.precipitation(it) },
                        "${units.windSpeed(h.windSpeed)} ${Geo.compass(h.windDirection)}",
                    ).joinToString(" • "),
                    WType.Caption, minSize = 8.sp,
                )
            }
            Text(units.tempSigned(h.temperature), style = WType.Title, textAlign = TextAlign.End)
        }
        if (open) {
            Spacer(Modifier.height(6.dp))
            ThinDivider()
            InfoRow("Gefühlt", units.tempSignedUnit(h.feelsLike))
            InfoRow("Niederschlag", units.precipitation(h.precipitation))
            h.precipitationProbability?.let { InfoRow("Wahrscheinlichkeit", "${it.roundToInt()}%") }
            h.snowfall?.let { InfoRow("Schneefall", units.snowCm(it)) }
            InfoRow("Wind", "${units.windSpeed(h.windSpeed)} aus ${Geo.compassLong(h.windDirection)}")
            h.windGust?.let { InfoRow("Böen", units.windSpeed(it)) }
            h.cloudCover?.let { InfoRow("Bewölkung", "${it.roundToInt()}%") }
            h.pressure?.let { InfoRow("Luftdruck", "${it.roundToInt()} hPa") }
            h.humidity?.let { InfoRow("Luftfeuchtigkeit", "${it.roundToInt()}%") }
            h.uvIndex?.let { InfoRow("UV-Index", Fmt.number(it, 1)) }
            h.freezingLevel?.let { InfoRow("Nullgradgrenze", "${it.roundToInt()} m") }
        }
    }
}

@Composable
fun DayRow(d: DailyPoint, units: Units, tz: String, gMin: Double, gMax: Double, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(62.dp)) {
            Text(Fmt.weekdayShort(d.date, tz), style = WType.RowBold)
            Text(Fmt.dayMonth(d.date), style = WType.Caption)
        }
        WeatherGlyph(d.condition, true, 20.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            AutoText(d.condition.shortLabel, WType.Row, minSize = 9.sp)
            AutoText(
                listOfNotNull(
                    d.precipitationProbabilityMax?.let { "${it.roundToInt()}%" },
                    d.precipitationSum?.takeIf { it > 0.05 }?.let { units.precipitation(it) },
                    d.snowfallSum?.takeIf { it > 0.05 }?.let { "Schnee ${units.snowCm(it)}" },
                ).joinToString(" • ").ifEmpty { "trocken" },
                WType.Caption, minSize = 8.sp,
            )
        }
        Text(units.tempSigned(d.tempMin), style = WType.RowBold.copy(color = WColors.LowTempText), modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
        Spacer(Modifier.width(6.dp))
        TempRangeBar(d.tempMin, d.tempMax, gMin, gMax, Modifier.width(64.dp))
        Spacer(Modifier.width(6.dp))
        Text(units.tempSigned(d.tempMax), style = WType.RowBold, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
    }
}

@Composable
fun DayDetailScreen(vm: MainViewModel, date: String, onBack: () -> Unit) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val weather = state.weather.data
    val day = weather?.daily?.firstOrNull { it.date == date }
    SubScreen(
        title = weather?.let { "${Fmt.weekdayLong(date, it.timezone)}, ${Fmt.dayMonth(date)}" } ?: "Tagesdetails",
        subtitle = state.place?.title,
        onBack = onBack,
    ) {
        if (weather == null || day == null) {
            item { LoadingBox(text = "Keine Daten für diesen Tag") }
            return@SubScreen
        }
        val tz = weather.timezone
        val hours = weather.hourly.filter { Instant.ofEpochMilli(it.time).atZone(Fmt.zone(tz)).toLocalDate().toString() == date }
        item {
            ScreenCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherGlyph(day.condition, true, 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(day.condition.label, style = WType.Condition)
                        Text("${units.tempSignedUnit(day.tempMin)} bis ${units.tempSignedUnit(day.tempMax)}", style = WType.Meta)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ThinDivider()
                InfoRow("Niederschlag", units.precipitation(day.precipitationSum))
                day.precipitationProbabilityMax?.let { InfoRow("Niederschlagswahrscheinlichkeit", "${it.roundToInt()}%") }
                if (weather.capabilities.snowfall) InfoRow("Schneefall", units.snowCm(day.snowfallSum))
                InfoRow("Wind max.", "${units.windSpeed(day.windSpeedMax)} aus ${Geo.compassLong(day.windDirectionDominant)}")
                day.windGustMax?.let { InfoRow("Böen max.", units.windSpeed(it)) }
                day.uvIndexMax?.let { InfoRow("UV-Index max.", Fmt.number(it, 1)) }
                InfoRow("Sonnenaufgang", Fmt.time(day.sunrise, tz))
                InfoRow("Sonnenuntergang", Fmt.time(day.sunset, tz))
                day.daylightDuration?.let { InfoRow("Tageslänge", Fmt.duration(it)) }
                day.sunshineDuration?.let { InfoRow("Sonnenscheindauer", Fmt.duration(it)) }
            }
        }
        if (hours.size >= 3) {
            item { HourlyCharts(hours, units, weather) }
            item { SectionTitle("Stunden") }
            items(hours, key = { it.time }) { h -> HourRow(h, units, tz) }
        } else {
            item {
                Text(
                    "Für diesen Tag liefert ${weather.providerName} keine stündlichen Werte.",
                    style = WType.Meta, modifier = Modifier.padding(horizontal = WDims.ScreenPadding + 4.dp),
                )
            }
        }
    }
}
