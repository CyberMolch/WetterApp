package de.wetterapp.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WeatherCondition.*
import de.wetterapp.mobile.ui.theme.LocalAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hochwertige, nativ gezeichnete Wettergrafiken (keine Emojis, keine Bitmaps):
 * Wolken mit Volumenverlauf, Sonne mit Glühen, Schneeflocken, Regen, Blitz, Nebel, Mond.
 */
private val CloudTop = Color(0xFFFFFFFF)
private val CloudMid = Color(0xFFE3EAF2)
private val CloudBottom = Color(0xFF9DB0C4)
private val CloudDarkTop = Color(0xFFB9C6D4)
private val CloudDarkBottom = Color(0xFF63778D)
private val SnowColor = Color(0xFFEAF5FF)
private val RainColor = Color(0xFF6FC3F7)

/**
 * Große Hauptgrafik (Hero). Bei aktivierten Animationen schwebt die Wolke leicht,
 * Schnee und Regen fallen, die Sonne glüht sanft und Gewitter blitzen.
 */
@Composable
fun WeatherArt(condition: WeatherCondition, isDay: Boolean, modifier: Modifier = Modifier) {
    val animate = LocalAnimationsEnabled.current
    val transition = rememberInfiniteTransition(label = "wetter")
    // Fallbewegung (0..1), schwebende Wolke (-1..1), pulsierendes Glühen (0..1)
    val fall = if (animate) transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (condition.isSnowy) 5200 else 1500, easing = LinearEasing)), label = "fall",
    ) else null
    val bob = if (animate) transition.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob",
    ) else null
    val glow = if (animate) transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow",
    ) else null
    val flash = if (animate && (condition == THUNDERSTORM || condition == HAIL)) transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "flash",
    ) else null
    val drift = if (animate && condition == FOG) transition.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift",
    ) else null

    Canvas(modifier) {
        // Animationswerte werden erst beim Zeichnen gelesen → nur Neuzeichnen, keine Recomposition.
        val phase = fall?.value ?: 0.35f
        val b = bob?.value ?: 0f
        val pulse = 1f + 0.06f * ((glow?.value ?: 0.5f) - 0.5f)
        val w = size.width
        val h = size.height
        val showSun = condition in listOf(CLEAR, MOSTLY_CLEAR, PARTLY_CLOUDY, SNOW_LIGHT, SNOW_SHOWERS, RAIN_SHOWERS, RAIN_LIGHT, DRIZZLE)
        val cloudy = condition != CLEAR && condition != UNKNOWN
        val dark = condition in listOf(RAIN_HEAVY, THUNDERSTORM, HAIL, SNOW_HEAVY, FREEZING_RAIN, OVERCAST)

        if (!cloudy) {
            if (isDay) drawSun(Offset(w * 0.5f, h * 0.45f), w * 0.2f, glow = w * 0.48f * pulse)
            else drawMoon(Offset(w * 0.5f, h * 0.45f + b * h * 0.01f), w * 0.2f)
            return@Canvas
        }
        if (showSun) {
            if (isDay) drawSun(Offset(w * 0.66f, h * 0.32f), w * 0.15f, glow = w * 0.36f * pulse)
            else drawMoon(Offset(w * 0.68f, h * 0.30f), w * 0.13f)
        }
        val cloudCenter = Offset(w * 0.47f, h * 0.43f)
        val cw = w * 0.84f
        val dy = b * h * 0.018f
        if (condition == FOG) {
            translate(top = dy) { drawCloud(cloudCenter.copy(y = h * 0.36f), cw * 0.85f, darkCloud = false) }
            drawFog(w, h, (drift?.value ?: 0f) * w * 0.04f)
            return@Canvas
        }
        // Niederschlag hinter der Wolke beginnen lassen
        val base = h * 0.6f
        when {
            condition.isSnowy -> drawSnowfall(w, base, h, heavy = condition == SNOW_HEAVY || condition == SNOW, phase = phase)
            condition == SLEET -> {
                drawRain(w, base, h, count = 3, phase = phase)
                drawSnowfall(w, base, h, heavy = false, offset = 0.5f, phase = phase)
            }
            condition == THUNDERSTORM || condition == HAIL -> {
                drawRain(w, base, h, count = 4, phase = phase)
                if (condition == HAIL) drawHail(w, base, h, phase)
            }
            condition.isRainy -> drawRain(w, base, h, count = if (condition == RAIN_HEAVY) 7 else if (condition == RAIN) 5 else 3, phase = phase)
            condition == WIND -> drawWindLines(w, h)
            else -> Unit
        }
        translate(top = dy) {
            if (condition == OVERCAST || condition == CLOUDY) {
                drawCloud(Offset(w * 0.62f, h * 0.36f - dy * 0.6f), cw * 0.62f, darkCloud = true, alpha = 0.85f)
            }
            drawCloud(cloudCenter, cw, darkCloud = dark)
        }
        if (condition == THUNDERSTORM || condition == HAIL) {
            // Kurzes, doppeltes Aufblitzen alle 4 s (ohne Animation dauerhaft sichtbar)
            val f = flash?.value
            val boltAlpha = when {
                f == null -> 1f
                f < 0.05f || f in 0.09f..0.13f -> 1f
                else -> 0f
            }
            if (boltAlpha > 0f) {
                drawBolt(Offset(w * 0.5f, base + dy), h * 0.32f, boltAlpha)
                if (f != null) drawCircle(Color.White.copy(alpha = 0.10f), w * 0.5f, Offset(w * 0.5f, h * 0.4f))
            }
        }
    }
}

/** Kleines Symbol für Listen (stündlich / 7 Tage). */
@Composable
fun WeatherGlyph(condition: WeatherCondition, isDay: Boolean = true, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        when {
            condition.isSnowy -> drawFlake(center, s * 0.46f, Color.White, s * 0.075f)
            condition == SLEET -> {
                drawSmallCloud(Offset(s * 0.5f, s * 0.4f), s * 0.9f)
                drawDrop(Offset(s * 0.32f, s * 0.86f), s * 0.11f)
                drawDot(Offset(s * 0.52f, s * 0.92f), s * 0.07f)
                drawDrop(Offset(s * 0.72f, s * 0.86f), s * 0.11f)
            }
            condition.isRainy -> {
                drawSmallCloud(Offset(s * 0.5f, s * 0.4f), s * 0.9f)
                drawDrop(Offset(s * 0.3f, s * 0.86f), s * 0.11f)
                drawDrop(Offset(s * 0.52f, s * 0.92f), s * 0.11f)
                drawDrop(Offset(s * 0.74f, s * 0.86f), s * 0.11f)
            }
            condition == THUNDERSTORM || condition == HAIL -> {
                drawSmallCloud(Offset(s * 0.5f, s * 0.38f), s * 0.9f)
                drawBolt(Offset(s * 0.5f, s * 0.6f), s * 0.42f)
            }
            condition == CLEAR -> if (isDay) drawSunGlyph(center, s * 0.22f) else drawMoon(center, s * 0.3f)
            condition == MOSTLY_CLEAR || condition == PARTLY_CLOUDY -> {
                if (isDay) drawSunGlyph(Offset(s * 0.64f, s * 0.38f), s * 0.17f) else drawMoon(Offset(s * 0.66f, s * 0.36f), s * 0.2f)
                drawSmallCloud(Offset(s * 0.44f, s * 0.6f), s * 0.8f)
            }
            condition == FOG -> {
                for (i in 0..2) {
                    val y = s * (0.35f + i * 0.17f)
                    drawLine(Color(0xFFCFD8E3), Offset(s * 0.12f + i * s * 0.06f, y), Offset(s * 0.88f - i * s * 0.04f, y), s * 0.09f, StrokeCap.Round)
                }
            }
            condition == WIND -> drawWindLines(s, s)
            condition == UNKNOWN -> drawCircle(Color(0x668D9DB0), s * 0.12f, center)
            else -> drawSmallCloud(Offset(s * 0.5f, s * 0.55f), s * 1.0f)
        }
    }
}

// ----------------------------------------------------------------------------------------

private fun DrawScope.drawSun(c: Offset, r: Float, glow: Float) {
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xCCFFE9A0), 0.35f to Color(0x66FFC94D), 0.7f to Color(0x1FFFB13B), 1f to Color(0x00FFB13B),
            center = c, radius = glow,
        ),
        glow, c,
    )
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFFBE6), Color(0xFFFFE07A), Color(0xFFFFB938)), center = c.copy(x = c.x - r * 0.25f, y = c.y - r * 0.25f), radius = r * 1.3f),
        r, c,
    )
}

private fun DrawScope.drawSunGlyph(c: Offset, r: Float) {
    val ray = Color(0xFFF7C443)
    for (i in 0 until 8) {
        val a = i * PI.toFloat() / 4
        drawLine(ray, Offset(c.x + cos(a) * r * 1.45f, c.y + sin(a) * r * 1.45f), Offset(c.x + cos(a) * r * 2.0f, c.y + sin(a) * r * 2.0f), r * 0.32f, StrokeCap.Round)
    }
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3B0), Color(0xFFF7C443), Color(0xFFF0A22E)), center = c, radius = r * 1.2f), r, c)
}

private fun DrawScope.drawMoon(c: Offset, r: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0x40DCE8FF), Color(0x00DCE8FF)), center = c, radius = r * 2.2f), r * 2.2f, c)
    val moon = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r))
    }
    val cut = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(c.x - r * 0.35f, c.y - r * 1.25f, c.x + r * 1.55f, c.y + r * 0.65f))
    }
    val crescent = Path().apply { op(moon, cut, androidx.compose.ui.graphics.PathOperation.Difference) }
    drawPath(crescent, Brush.linearGradient(listOf(Color(0xFFFFF8E1), Color(0xFFD8DEE9)), start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r)))
}

/** Volumige Wolke aus überlagerten Kreisen mit vertikalem Verlauf und weichem Schatten. */
private fun DrawScope.drawCloud(c: Offset, width: Float, darkCloud: Boolean, alpha: Float = 1f) {
    val h = width * 0.52f
    val left = c.x - width / 2
    val bottom = c.y + h * 0.42f
    val top = c.y - h * 0.58f
    val brush = Brush.verticalGradient(
        if (darkCloud) listOf(CloudDarkTop, CloudDarkBottom) else listOf(CloudTop, CloudMid, CloudBottom),
        startY = top, endY = bottom,
    )
    // Schatten
    drawOval(
        Brush.radialGradient(listOf(Color(0x55000814), Color(0x00000814)), center = Offset(c.x, bottom + h * 0.06f), radius = width * 0.5f),
        topLeft = Offset(left, bottom - h * 0.12f), size = Size(width, h * 0.36f), alpha = alpha,
    )
    val circles = listOf(
        Triple(0.22f, 0.66f, 0.21f),
        Triple(0.40f, 0.40f, 0.27f),
        Triple(0.63f, 0.30f, 0.30f),
        Triple(0.82f, 0.60f, 0.20f),
        Triple(0.52f, 0.62f, 0.26f),
    )
    for ((fx, fy, fr) in circles) {
        drawCircle(brush, width * fr, Offset(left + width * fx, top + h * fy * 1.15f), alpha = alpha)
    }
    drawRoundRect(
        brush, topLeft = Offset(left + width * 0.08f, c.y + h * 0.02f), size = Size(width * 0.84f, bottom - (c.y + h * 0.02f)),
        cornerRadius = CornerRadius(h * 0.4f), alpha = alpha,
    )
    // Lichtkante oben
    drawCircle(
        Brush.radialGradient(listOf(Color(0x66FFFFFF), Color(0x00FFFFFF)), center = Offset(left + width * 0.6f, top + h * 0.2f), radius = width * 0.3f),
        width * 0.3f, Offset(left + width * 0.6f, top + h * 0.2f), alpha = alpha,
    )
}

private fun DrawScope.drawSmallCloud(c: Offset, width: Float) {
    val h = width * 0.5f
    val brush = Brush.verticalGradient(listOf(Color(0xFFF7FAFD), Color(0xFFBFCBD8)), startY = c.y - h * 0.6f, endY = c.y + h * 0.45f)
    drawCircle(brush, width * 0.2f, Offset(c.x - width * 0.18f, c.y + h * 0.05f))
    drawCircle(brush, width * 0.26f, Offset(c.x + width * 0.06f, c.y - h * 0.12f))
    drawCircle(brush, width * 0.17f, Offset(c.x + width * 0.28f, c.y + h * 0.12f))
    drawRoundRect(brush, Offset(c.x - width * 0.36f, c.y), Size(width * 0.78f, h * 0.45f), CornerRadius(h * 0.25f))
}

fun DrawScope.drawFlake(c: Offset, r: Float, color: Color, stroke: Float) {
    for (i in 0 until 6) {
        val a = (i * 60 - 90) * PI.toFloat() / 180f
        val end = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
        drawLine(color, c, end, stroke, StrokeCap.Round)
        val bx = c.x + cos(a) * r * 0.58f
        val by = c.y + sin(a) * r * 0.58f
        for (sgn in listOf(-1f, 1f)) {
            val ba = a + sgn * 0.75f
            drawLine(color, Offset(bx, by), Offset(bx + cos(ba) * r * 0.32f, by + sin(ba) * r * 0.32f), stroke * 0.9f, StrokeCap.Round)
        }
    }
}

/** Sanftes Ein- und Ausblenden am oberen/unteren Rand der Fallstrecke. */
private fun fade(p: Float): Float = (p / 0.15f).coerceIn(0f, 1f) * ((1f - p) / 0.3f).coerceIn(0f, 1f)

private fun DrawScope.drawSnowfall(w: Float, top: Float, h: Float, heavy: Boolean, offset: Float = 0f, phase: Float = 0.35f) {
    val flakes = listOf(
        Triple(0.28f, 0.10f, 0.075f), Triple(0.52f, 0.37f, 0.08f), Triple(0.73f, 0.66f, 0.065f),
        Triple(0.40f, 0.83f, 0.065f), Triple(0.62f, 0.18f, 0.05f),
    ).let { if (heavy) it + listOf(Triple(0.18f, 0.55f, 0.055f), Triple(0.84f, 0.26f, 0.05f)) else it }
    val span = h - top
    flakes.forEachIndexed { i, (fx, fy, fr) ->
        val p = (fy + phase + offset) % 1f
        val sway = sin((p * 2f * PI.toFloat()) + i) * w * 0.025f
        val x = w * fx + sway
        drawFlake(Offset(x, top + span * p), w * fr, SnowColor.copy(alpha = fade(p)), w * 0.011f)
    }
    val dots = listOf(0.2f to 0.05f, 0.35f to 0.22f, 0.46f to 0.45f, 0.58f to 0.68f, 0.66f to 0.92f, 0.8f to 0.4f, 0.24f to 0.75f, 0.86f to 0.12f)
    dots.forEachIndexed { i, (dx, dy) ->
        val p = (dy + phase * 1.35f + offset) % 1f
        drawCircle(Color(0xFFDDEBFA).copy(alpha = 0.8f * fade(p)), w * 0.012f, Offset(w * dx + sin(p * 6f + i) * w * 0.01f, top + span * p))
    }
}

private fun DrawScope.drawRain(w: Float, top: Float, h: Float, count: Int, phase: Float = 0.35f) {
    val span = h - top
    val len = span * 0.26f
    for (i in 0 until count) {
        val fx = 0.25f + i * (0.5f / (count - 1).coerceAtLeast(1))
        val p = ((i * 0.37f) % 1f + phase) % 1f
        val y0 = top + (span - len) * p
        val a = fade(p)
        drawLine(
            Brush.verticalGradient(listOf(RainColor.copy(alpha = 0f), RainColor.copy(alpha = a)), startY = y0, endY = y0 + len),
            Offset(w * fx + len * 0.18f - p * len * 0.18f, y0), Offset(w * fx - p * len * 0.18f, y0 + len), w * 0.022f, StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawHail(w: Float, top: Float, h: Float, phase: Float = 0.35f) {
    val span = h - top
    listOf(0.32f to 0.55f, 0.6f to 0.1f, 0.72f to 0.8f).forEach { (fx, fy) ->
        val p = (fy + phase) % 1f
        drawCircle(Color(0xFFE6F2FF).copy(alpha = fade(p)), w * 0.025f, Offset(w * fx, top + span * p))
    }
}

private fun DrawScope.drawBolt(top: Offset, len: Float, alpha: Float = 1f) {
    val p = Path().apply {
        moveTo(top.x + len * 0.08f, top.y)
        lineTo(top.x - len * 0.22f, top.y + len * 0.55f)
        lineTo(top.x + len * 0.02f, top.y + len * 0.55f)
        lineTo(top.x - len * 0.12f, top.y + len)
        lineTo(top.x + len * 0.28f, top.y + len * 0.4f)
        lineTo(top.x + len * 0.04f, top.y + len * 0.4f)
        lineTo(top.x + len * 0.22f, top.y)
        close()
    }
    drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFF1A8), Color(0xFFF7B731)), startY = top.y, endY = top.y + len), alpha = alpha)
}

private fun DrawScope.drawFog(w: Float, h: Float, shift: Float = 0f) {
    for (i in 0..3) {
        val y = h * (0.62f + i * 0.09f)
        val dx = if (i % 2 == 0) shift else -shift
        drawLine(Color(0xB3D6DFEA), Offset(w * (0.12f + i * 0.05f) + dx, y), Offset(w * (0.86f - i * 0.03f) + dx, y), h * 0.035f, StrokeCap.Round)
    }
}

private fun DrawScope.drawWindLines(w: Float, h: Float) {
    val c = Color(0xFFD5DEE8)
    drawLine(c, Offset(w * 0.15f, h * 0.4f), Offset(w * 0.7f, h * 0.4f), h * 0.06f, StrokeCap.Round)
    drawLine(c, Offset(w * 0.25f, h * 0.55f), Offset(w * 0.85f, h * 0.55f), h * 0.06f, StrokeCap.Round)
    drawLine(c, Offset(w * 0.15f, h * 0.7f), Offset(w * 0.6f, h * 0.7f), h * 0.06f, StrokeCap.Round)
}

private fun DrawScope.drawDrop(c: Offset, r: Float) {
    val p = Path().apply {
        moveTo(c.x, c.y - r * 1.8f)
        cubicTo(c.x + r * 0.2f, c.y - r * 0.9f, c.x + r, c.y - r * 0.3f, c.x + r, c.y + r * 0.2f)
        cubicTo(c.x + r, c.y + r * 0.8f, c.x + r * 0.5f, c.y + r * 1.1f, c.x, c.y + r * 1.1f)
        cubicTo(c.x - r * 0.5f, c.y + r * 1.1f, c.x - r, c.y + r * 0.8f, c.x - r, c.y + r * 0.2f)
        cubicTo(c.x - r, c.y - r * 0.3f, c.x - r * 0.2f, c.y - r * 0.9f, c.x, c.y - r * 1.8f)
        close()
    }
    drawPath(p, RainColor)
}

private fun DrawScope.drawDot(c: Offset, r: Float) = drawCircle(SnowColor, r, c)

/** Berg mit Schneekappe und Pegellatte (Schneekarte). */
@Composable
fun MountainArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val mountain = Path().apply {
            moveTo(0f, h)
            lineTo(w * 0.28f, h * 0.42f)
            lineTo(w * 0.38f, h * 0.55f)
            lineTo(w * 0.55f, h * 0.12f)
            lineTo(w * 0.8f, h)
            close()
        }
        drawPath(mountain, Brush.verticalGradient(listOf(Color(0xFFDCE8F4), Color(0xFF8FA8C2), Color(0xFF5E7894))))
        val cap = Path().apply {
            moveTo(w * 0.55f, h * 0.12f)
            lineTo(w * 0.465f, h * 0.34f)
            lineTo(w * 0.52f, h * 0.3f)
            lineTo(w * 0.56f, h * 0.38f)
            lineTo(w * 0.6f, h * 0.27f)
            lineTo(w * 0.635f, h * 0.33f)
            close()
        }
        drawPath(cap, Color.White)
        drawPath(mountain, Color(0x33FFFFFF), style = Stroke(w * 0.012f))
        // Pegellatte
        val x = w * 0.9f
        val ruler = Color(0xFFC9D6E3)
        drawLine(ruler, Offset(x, h * 0.05f), Offset(x, h), w * 0.025f, StrokeCap.Round)
        for (i in 0..7) {
            val y = h * (0.08f + i * 0.125f)
            drawLine(ruler, Offset(x - w * (if (i % 2 == 0) 0.11f else 0.07f), y), Offset(x, y), w * 0.02f, StrokeCap.Round)
        }
    }
}

/** Gelbe Blütendolde mit Blättern (Pollenkarte). */
@Composable
fun FlowerArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stem = Color(0xFF4FA35A)
        drawLine(stem, Offset(w * 0.5f, h * 0.45f), Offset(w * 0.5f, h), w * 0.05f, StrokeCap.Round)
        val leafBrush = Brush.linearGradient(listOf(Color(0xFF7ACB6E), Color(0xFF3E8E4A)))
        val leftLeaf = Path().apply {
            moveTo(w * 0.5f, h * 0.85f)
            quadraticTo(w * 0.05f, h * 0.82f, w * 0.02f, h * 0.6f)
            quadraticTo(w * 0.35f, h * 0.6f, w * 0.5f, h * 0.85f)
        }
        val rightLeaf = Path().apply {
            moveTo(w * 0.5f, h * 0.85f)
            quadraticTo(w * 0.95f, h * 0.82f, w * 0.98f, h * 0.6f)
            quadraticTo(w * 0.65f, h * 0.6f, w * 0.5f, h * 0.85f)
        }
        drawPath(leftLeaf, leafBrush)
        drawPath(rightLeaf, leafBrush)
        val center = Offset(w * 0.5f, h * 0.3f)
        val blossom = listOf(
            0f to 0f, -0.16f to -0.04f, 0.16f to -0.04f, -0.08f to -0.15f, 0.08f to -0.15f,
            -0.12f to 0.1f, 0.12f to 0.1f, 0f to 0.14f, 0f to -0.24f,
        )
        for ((dx, dy) in blossom) {
            val p = Offset(center.x + w * dx, center.y + h * dy * 0.75f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE680), Color(0xFFF2B630)), center = p, radius = w * 0.11f), w * 0.09f, p)
        }
        // Pollenpunkte
        listOf(0.82f to 0.12f, 0.92f to 0.22f, 0.78f to 0.02f).forEach { (fx, fy) ->
            drawCircle(Color(0xFFF7D154), w * 0.025f, Offset(w * fx, h * fy))
        }
    }
}
