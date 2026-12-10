package de.wetterapp.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wetterapp.mobile.ui.theme.Inter
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WType

data class ChartSeries(
    val values: List<Double?>,
    val color: Color,
    val fill: Boolean = false,
    val dashed: Boolean = false,
    val label: String = "",
)

/**
 * Einfaches, performantes Liniendiagramm mit optionalen Balken (z. B. Niederschlag),
 * x-Beschriftung und "Jetzt"-Markierung.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    xLabels: List<String>,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp,
    bars: List<Double?>? = null,
    barColor: Color = WColors.Drop.copy(alpha = 0.55f),
    barMax: Double? = null,
    nowIndex: Int? = null,
    labelEvery: Int = 3,
    valueFormatter: ((Double) -> String)? = null,
    yMinOverride: Double? = null,
    yMaxOverride: Double? = null,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = Inter, fontSize = 9.5.sp, color = WColors.TextTertiary)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = maxOf(series.maxOfOrNull { it.values.size } ?: 0, bars?.size ?: 0)
            if (n < 2) return@Canvas
            val leftPad = 30.dp.toPx()
            val bottomPad = 16.dp.toPx()
            val topPad = 8.dp.toPx()
            val w = size.width - leftPad
            val h = size.height - bottomPad - topPad
            val all = series.flatMap { it.values }.filterNotNull()
            var yMin = yMinOverride ?: (all.minOrNull() ?: 0.0)
            var yMax = yMaxOverride ?: (all.maxOrNull() ?: 1.0)
            if (yMax - yMin < 1.0) { yMax += 0.5; yMin -= 0.5 }
            val pad = (yMax - yMin) * 0.12
            if (yMinOverride == null) yMin -= pad
            if (yMaxOverride == null) yMax += pad
            val decimals = if (yMax - yMin < 4.0) 1 else 0
            val fmt: (Double) -> String = valueFormatter ?: { v -> String.format(java.util.Locale.GERMANY, "%.${decimals}f", v) }
            fun x(i: Int) = leftPad + w * i / (n - 1).toFloat()
            fun y(v: Double) = topPad + h * (1f - ((v - yMin) / (yMax - yMin)).toFloat())

            // Gitterlinien + y-Beschriftung
            for (k in 0..3) {
                val v = yMin + (yMax - yMin) * k / 3
                val yy = y(v)
                drawLine(WColors.Divider, Offset(leftPad, yy), Offset(size.width, yy), 1f)
                val t = measurer.measure(fmt(v), labelStyle)
                drawText(t, topLeft = Offset(0f, yy - t.size.height / 2f))
            }
            // Balken
            if (bars != null) {
                val bMax = barMax ?: (bars.filterNotNull().maxOrNull()?.takeIf { it > 0 } ?: 1.0)
                val bw = (w / n) * 0.6f
                bars.forEachIndexed { i, v ->
                    if (v != null && v > 0) {
                        val bh = (h * (v / bMax).toFloat()).coerceAtMost(h)
                        drawRect(barColor, Offset(x(i) - bw / 2, topPad + h - bh), Size(bw, bh))
                    }
                }
            }
            // Linien
            for (s in series) {
                val path = Path()
                var started = false
                var firstX = 0f
                var lastX = 0f
                s.values.forEachIndexed { i, v ->
                    if (v == null) return@forEachIndexed
                    if (!started) { path.moveTo(x(i), y(v)); started = true; firstX = x(i) } else path.lineTo(x(i), y(v))
                    lastX = x(i)
                }
                if (!started) continue
                if (s.fill) {
                    val fillPath = Path().apply {
                        addPath(path)
                        lineTo(lastX, topPad + h)
                        lineTo(firstX, topPad + h)
                        close()
                    }
                    drawPath(fillPath, Brush.verticalGradient(listOf(s.color.copy(alpha = 0.35f), s.color.copy(alpha = 0.02f)), startY = topPad, endY = topPad + h))
                }
                drawPath(
                    path, s.color,
                    style = Stroke(
                        width = 2.dp.toPx(), cap = StrokeCap.Round,
                        pathEffect = if (s.dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) else null,
                    ),
                )
            }
            // Jetzt
            if (nowIndex != null && nowIndex in 0 until n) {
                val xx = x(nowIndex)
                drawLine(WColors.AccentLight.copy(alpha = 0.7f), Offset(xx, topPad), Offset(xx, topPad + h), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            // x-Beschriftung
            xLabels.forEachIndexed { i, l ->
                if (i % labelEvery == 0 && l.isNotEmpty()) {
                    val t = measurer.measure(l, labelStyle)
                    val xx = (x(i) - t.size.width / 2f).coerceIn(leftPad, size.width - t.size.width)
                    drawText(t, topLeft = Offset(xx, size.height - t.size.height))
                }
            }
        }
        if (series.any { it.label.isNotEmpty() }) {
            Row(Modifier.padding(top = 6.dp, start = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                series.filter { it.label.isNotEmpty() }.forEach { s ->
                    Dot(s.color, 7.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(s.label, style = WType.Caption)
                    Spacer(Modifier.width(12.dp))
                }
            }
        }
    }
}
