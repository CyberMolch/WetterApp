package de.wetterapp.mobile.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WeatherCondition.*
import de.wetterapp.mobile.ui.theme.LocalAnimationsEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nur Debug-Builds: feste Szene für automatische Screenshot-Tests (adb: --es demo_condition RAIN --ez demo_night true).
 * In Release-Builds wird nichts davon gesetzt.
 */
object SceneDemo {
    val condition = androidx.compose.runtime.mutableStateOf<WeatherCondition?>(null)
    val night = androidx.compose.runtime.mutableStateOf<Boolean?>(null)
    val elevation = androidx.compose.runtime.mutableStateOf<Double?>(null)
    val snow = androidx.compose.runtime.mutableStateOf<Boolean?>(null)

    fun apply(intent: android.content.Intent?) {
        val name = intent?.getStringExtra("demo_condition") ?: return
        condition.value = WeatherCondition.entries.firstOrNull { it.name == name }
        night.value = if (intent.hasExtra("demo_night")) intent.getBooleanExtra("demo_night", false) else null
        elevation.value = intent.getStringExtra("demo_elevation")?.toDoubleOrNull()
        snow.value = if (intent.hasExtra("demo_snow")) intent.getBooleanExtra("demo_snow", false) else null
    }
}

/**
 * Animierter, wetterabhängiger Hintergrund für „Aktuelles Wetter“.
 *
 * Alles wird nativ gezeichnet (keine Fotos, keine Bitmaps): Himmelverlauf nach Wetter und Tageszeit,
 * Sonne bzw. Mond mit Leuchten, Sterne, ziehende Wolkenbänke, Landschaft passend zur Höhe
 * (Flachland mit Baumreihe, Hügelland, Berge) mit oder ohne Schneedecke sowie fallender Schnee,
 * Regen, Graupel/Hagel, Nebelschwaden, Windschlieren und Blitze. Unten blendet die Szene weich in
 * den App-Hintergrund aus. Bei ausgeschalteten Animationen bleibt ein ruhiges Standbild.
 */
@Composable
fun WeatherScene(
    condition: WeatherCondition,
    isDay: Boolean,
    elevation: Double?,
    snowOnGround: Boolean,
    windKmh: Double?,
    windDirection: Double?,
    modifier: Modifier = Modifier,
) {
    val animate = LocalAnimationsEnabled.current
    val stormy = condition == THUNDERSTORM || condition == HAIL
    // Eine gemeinsame Zeitachse (60 s); alle Bewegungen laufen mit ganzzahligen Vielfachen → nahtlose Schleife.
    // Bewusst auf ~30 Bilder/s begrenzt (schont Akku und schwache Geräte); pausiert automatisch außerhalb des Bildschirms.
    val time = remember { mutableFloatStateOf(0.37f) }
    val flash = remember { mutableFloatStateOf(0.5f) }
    if (animate) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            var last = 0L
            while (true) {
                withFrameMillis { ms ->
                    if (ms - last >= 33L) {
                        last = ms
                        val e = ms - start
                        time.floatValue = (e % 60_000L) / 60_000f
                        flash.floatValue = (e % 7_000L) / 7_000f
                    }
                }
            }
        }
    }

    val kind = SceneKind.of(condition)
    val terrain = Terrain.of(elevation)
    // Wind treibt Niederschlag schräg: Richtung (Wind aus Westen → nach rechts), Stärke begrenzt.
    val windFactor = (((windKmh ?: 8.0) / 40.0).coerceIn(0.05, 1.0)).toFloat() *
        (if (windDirection != null && windDirection in 0.0..180.0) -1f else 1f)

    Spacer(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val horizon = h * 0.80f
                val sky = skyBrush(kind, isDay, h)
                val land = landscape(terrain, w, h, horizon)
                val particles = Particles.make(kind, condition)
                val stars = if (!isDay && (kind == SceneKind.CLEAR || kind == SceneKind.PARTLY)) Stars.make(70) else emptyList()
                val clouds = Clouds.make(kind)
                val cloudPuffs = cloudBrushes(clouds, kind, isDay, w)
                val fogBands = if (kind == SceneKind.FOG) fogBrushes(w, h) else emptyList()
                val fadeMask = Brush.verticalGradient(0f to Color.Black, 0.86f to Color.Black, 1f to Color.Transparent)
                val textScrim = Brush.horizontalGradient(
                    0f to Color(0xA6071120), 0.55f to Color(0x40071120), 0.8f to Color(0x00071120),
                )
                onDrawBehind {
                    val t = time.floatValue
                    drawRect(sky)
                    drawStars(stars, t)
                    drawCelestial(kind, isDay, w, h)
                    drawClouds(clouds, cloudPuffs, w, h, t)
                    drawLandscape(land, terrain, kind, isDay, snowOnGround, w, h, horizon)
                    if (kind == SceneKind.FOG) drawFog(fogBands, w, h, t)
                    drawParticles(particles, w, h, t, windFactor)
                    if (condition == WIND) drawWindStreaks(w, h, t)
                    if (stormy && animate) drawLightning(flash.floatValue, w, h, horizon)
                    // Lesbarkeit des Textes links
                    drawRect(textScrim)
                    // Weiches Ausblenden in den Seitenhintergrund
                    drawRect(fadeMask, blendMode = BlendMode.DstIn)
                }
            },
    )
}

// ------------------------------------------------------------------------------------------------

private enum class SceneKind {
    CLEAR, PARTLY, CLOUDY, RAIN, SNOW, SLEET, STORM, FOG;

    companion object {
        fun of(c: WeatherCondition): SceneKind = when {
            c == WeatherCondition.CLEAR || c == WeatherCondition.MOSTLY_CLEAR -> SceneKind.CLEAR
            c == WeatherCondition.PARTLY_CLOUDY -> SceneKind.PARTLY
            c == WeatherCondition.CLOUDY || c == WeatherCondition.OVERCAST || c == WeatherCondition.WIND -> SceneKind.CLOUDY
            c == WeatherCondition.FOG -> SceneKind.FOG
            c == WeatherCondition.THUNDERSTORM || c == WeatherCondition.HAIL -> SceneKind.STORM
            c == WeatherCondition.SLEET || c == WeatherCondition.FREEZING_RAIN -> SceneKind.SLEET
            c.isSnowy -> SceneKind.SNOW
            c.isRainy -> SceneKind.RAIN
            else -> SceneKind.CLOUDY
        }
    }
}

private enum class Terrain {
    FLAT, HILLS, MOUNTAINS;

    companion object {
        fun of(elevation: Double?): Terrain = when {
            elevation == null || elevation < 220 -> FLAT
            elevation < 650 -> HILLS
            else -> MOUNTAINS
        }
    }
}

private fun c(hex: Long) = Color(hex)

/** Himmel: oben dunkel, zum Horizont heller – abgestimmt auf die dunkle App-Oberfläche. */
private fun skyBrush(kind: SceneKind, isDay: Boolean, h: Float): Brush {
    val day = when (kind) {
        SceneKind.CLEAR -> listOf(c(0xFF143A63), c(0xFF2B679C), c(0xFF6FA3C8))
        SceneKind.PARTLY -> listOf(c(0xFF183A5C), c(0xFF35628A), c(0xFF7D9DB7))
        SceneKind.CLOUDY -> listOf(c(0xFF223243), c(0xFF3A4C5E), c(0xFF6A7B8B))
        SceneKind.RAIN -> listOf(c(0xFF19222E), c(0xFF2A3848), c(0xFF4C5E6F))
        SceneKind.SNOW -> listOf(c(0xFF1F2D40), c(0xFF384A60), c(0xFF7A8A9C))
        SceneKind.SLEET -> listOf(c(0xFF1C2735), c(0xFF314254), c(0xFF627485))
        SceneKind.STORM -> listOf(c(0xFF10161F), c(0xFF1E2733), c(0xFF384352))
        SceneKind.FOG -> listOf(c(0xFF34404D), c(0xFF55616E), c(0xFF8A95A2))
    }
    val colors = if (isDay) day else {
        val night = c(0xFF040914)
        when (kind) {
            SceneKind.CLEAR -> listOf(c(0xFF040A18), c(0xFF0B1A33), c(0xFF1F3354))
            SceneKind.PARTLY -> listOf(c(0xFF060C1A), c(0xFF0F1D33), c(0xFF26384F))
            else -> day.map { lerp(it, night, 0.62f) }
        }
    }
    return Brush.verticalGradient(0f to colors[0], 0.5f to colors[1], 0.78f to colors[2], 1f to colors[2], startY = 0f, endY = h)
}

// ---- Sterne -------------------------------------------------------------------------------------

private class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Int)

private object Stars {
    fun make(n: Int): List<Star> = List(n) { i ->
        Star(rnd(i, 1), rnd(i, 2) * 0.62f, 0.6f + rnd(i, 3) * 1.3f, rnd(i, 4), 3 + (i % 5))
    }
}

private fun DrawScope.drawStars(stars: List<Star>, t: Float) {
    val d = density
    stars.forEach { s ->
        val tw = 0.35f + 0.65f * abs(sin((t * s.speed + s.phase) * PI.toFloat()))
        drawCircle(Color.White.copy(alpha = 0.75f * tw), s.r * d, Offset(s.x * size.width, s.y * size.height))
    }
}

// ---- Sonne / Mond -------------------------------------------------------------------------------

private fun DrawScope.drawCelestial(kind: SceneKind, isDay: Boolean, w: Float, h: Float) {
    val center = Offset(w * 0.82f, h * 0.22f)
    val r = h * 0.075f
    val strength = when (kind) {
        SceneKind.CLEAR -> 1f
        SceneKind.PARTLY -> 0.85f
        SceneKind.CLOUDY, SceneKind.SNOW, SceneKind.FOG -> 0.32f
        SceneKind.RAIN, SceneKind.SLEET -> 0.2f
        SceneKind.STORM -> 0f
    }
    if (strength <= 0f) return
    if (isDay) {
        val glow = h * 0.55f
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFFFE7A8).copy(alpha = 0.55f * strength),
                0.25f to Color(0xFFFFC566).copy(alpha = 0.22f * strength),
                1f to Color(0x00FFB040),
                center = center, radius = glow,
            ),
            glow, center,
        )
        if (strength > 0.5f) {
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFFFFCEB), Color(0xFFFFE38A), Color(0xFFFFC24A)), center = center, radius = r * 1.2f),
                r, center, alpha = strength,
            )
        }
    } else {
        val glow = h * 0.38f
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFCFDDF5).copy(alpha = 0.28f * strength), Color(0x00CFDDF5)), center = center, radius = glow),
            glow, center,
        )
        if (strength > 0.5f) {
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF9E8), Color(0xFFD9E0EA)), center = center, radius = r), r * 0.85f, center, alpha = strength)
            // Krater
            drawCircle(Color(0x22394A60), r * 0.18f, center + Offset(-r * 0.25f, -r * 0.15f))
            drawCircle(Color(0x1A394A60), r * 0.12f, center + Offset(r * 0.28f, r * 0.2f))
        }
    }
}

// ---- Wolken -------------------------------------------------------------------------------------

private class CloudBank(val y: Float, val scale: Float, val seed: Float, val speed: Int, val dark: Boolean, val alpha: Float)

private object Clouds {
    fun make(kind: SceneKind): List<CloudBank> {
        val (n, dark) = when (kind) {
            SceneKind.CLEAR -> 1 to false
            SceneKind.PARTLY -> 4 to false
            SceneKind.CLOUDY -> 7 to false
            SceneKind.FOG -> 4 to false
            SceneKind.SNOW -> 7 to false
            SceneKind.RAIN, SceneKind.SLEET -> 8 to true
            SceneKind.STORM -> 9 to true
        }
        return List(n) { i ->
            CloudBank(
                y = 0.06f + rnd(i, 11) * 0.42f,
                scale = 0.55f + rnd(i, 12) * 0.7f,
                seed = rnd(i, 13),
                speed = 1 + (i % 2),
                dark = dark && i % 3 != 0,
                alpha = if (kind == SceneKind.CLEAR) 0.18f else 0.30f + rnd(i, 14) * 0.35f,
            )
        }
    }
}

/** Ein weicher Fleck einer Wolkenbank: Mittelpunkt relativ zur Bank, Radius und vorberechneter Verlauf. */
private class Puff(val center: Offset, val radius: Float, val brush: Brush)

private fun cloudBrushes(clouds: List<CloudBank>, kind: SceneKind, isDay: Boolean, w: Float): List<List<Puff>> =
    clouds.map { cb ->
        val cw = w * 0.55f * cb.scale
        val base = when {
            cb.dark -> if (isDay) Color(0xFF27313D) else Color(0xFF121820)
            kind == SceneKind.SNOW -> if (isDay) Color(0xFFC9D3DF) else Color(0xFF4A5566)
            else -> if (isDay) Color(0xFFE2E9F1) else Color(0xFF5A6678)
        }
        val offsets = listOf(-0.32f to 0.05f, -0.12f to -0.12f, 0.1f to -0.06f, 0.3f to 0.06f, 0f to 0.12f)
        offsets.mapIndexed { i, (dx, dy) ->
            val r = cw * (0.28f + 0.06f * ((i + 1) % 3))
            val c = Offset(dx * cw, dy * cw * 0.45f)
            Puff(
                c, r,
                Brush.radialGradient(
                    0f to base.copy(alpha = cb.alpha), 0.55f to base.copy(alpha = cb.alpha * 0.55f), 1f to base.copy(alpha = 0f),
                    center = c, radius = r,
                ),
            )
        }
    }

private fun DrawScope.drawClouds(clouds: List<CloudBank>, puffs: List<List<Puff>>, w: Float, h: Float, t: Float) {
    clouds.forEachIndexed { k, cb ->
        val cw = w * 0.55f * cb.scale
        val x = ((cb.seed + t * cb.speed) % 1f) * (w + cw * 2) - cw
        translate(left = x, top = h * cb.y) {
            puffs[k].forEach { p -> drawCircle(p.brush, p.radius, p.center) }
        }
    }
}

// ---- Landschaft ---------------------------------------------------------------------------------

private class Land(val far: Path, val near: Path, val trees: Path, val caps: Path?)

private fun landscape(terrain: Terrain, w: Float, h: Float, horizon: Float): Land {
    val far = Path()
    val near = Path()
    val trees = Path()
    var caps: Path? = null
    when (terrain) {
        Terrain.FLAT -> {
            // Ferne, flache Baumreihe am Horizont
            far.moveTo(0f, h)
            far.lineTo(0f, horizon)
            var x = 0f
            var i = 0
            while (x <= w) {
                val treeH = h * (0.025f + rnd(i, 21) * 0.045f)
                val tw = w * (0.012f + rnd(i, 22) * 0.02f)
                if (rnd(i, 23) > 0.45f) {
                    // Nadelbaum
                    far.lineTo(x, horizon)
                    far.lineTo(x + tw / 2, horizon - treeH)
                    far.lineTo(x + tw, horizon)
                } else {
                    // Laubbaum (rund)
                    far.lineTo(x, horizon)
                    far.quadraticTo(x + tw / 2, horizon - treeH * 1.5f, x + tw, horizon)
                }
                x += tw
                i++
            }
            far.lineTo(w, horizon)
            far.lineTo(w, h)
            far.close()
            // Feld bis zum unteren Rand
            near.moveTo(0f, horizon + h * 0.01f)
            near.lineTo(w, horizon + h * 0.005f)
            near.lineTo(w, h)
            near.lineTo(0f, h)
            near.close()
            // Einzelne kahle Bäume rechts im Vordergrund
            listOf(0.88f to 0.11f, 0.95f to 0.085f, 0.06f to 0.07f).forEach { (fx, fh) ->
                val bx = w * fx
                val by = horizon + h * 0.03f
                val th = h * fh
                trees.moveTo(bx, by)
                trees.lineTo(bx, by - th)
                for (b in 0 until 5) {
                    val yy = by - th * (0.45f + b * 0.12f)
                    val len = th * (0.35f - b * 0.05f)
                    trees.moveTo(bx, yy)
                    trees.lineTo(bx - len * 0.8f, yy - len * 0.6f)
                    trees.moveTo(bx, yy)
                    trees.lineTo(bx + len * 0.8f, yy - len * 0.55f)
                }
            }
        }
        Terrain.HILLS -> {
            far.moveTo(0f, h)
            val steps = 40
            for (s in 0..steps) {
                val x = w * s / steps
                val y = horizon - h * (0.06f + 0.035f * sin(s * 0.45f) + 0.02f * sin(s * 1.3f + 1f))
                far.lineTo(x, y)
            }
            far.lineTo(w, h)
            far.close()
            near.moveTo(0f, h)
            for (s in 0..steps) {
                val x = w * s / steps
                val y = horizon + h * (0.02f - 0.03f * sin(s * 0.3f + 2f))
                near.lineTo(x, y)
                if (s % 3 == 0 && rnd(s, 31) > 0.3f) {
                    val th = h * (0.025f + rnd(s, 32) * 0.03f)
                    trees.moveTo(x - th * 0.25f, y)
                    trees.lineTo(x, y - th)
                    trees.lineTo(x + th * 0.25f, y)
                    trees.close()
                }
            }
            near.lineTo(w, h)
            near.close()
        }
        Terrain.MOUNTAINS -> {
            val peaks = listOf(0f to 0.12f, 0.12f to 0.26f, 0.24f to 0.16f, 0.38f to 0.34f, 0.52f to 0.2f, 0.66f to 0.38f, 0.8f to 0.22f, 0.92f to 0.3f, 1f to 0.18f)
            far.moveTo(0f, h)
            peaks.forEach { (fx, fh) -> far.lineTo(w * fx, horizon - h * fh) }
            far.lineTo(w, h)
            far.close()
            val capPath = Path()
            peaks.forEachIndexed { i, (fx, fh) ->
                if (fh > 0.2f && i in 1 until peaks.lastIndex) {
                    val px = w * fx
                    val py = horizon - h * fh
                    val (lx, lh) = peaks[i - 1]
                    val (rx, rh) = peaks[i + 1]
                    val f = 0.28f
                    capPath.moveTo(px, py)
                    capPath.lineTo(px + (w * lx - px) * f, py + ((horizon - h * lh) - py) * f)
                    capPath.lineTo(px + (w * lx - px) * f * 0.6f + w * 0.01f, py + ((horizon - h * lh) - py) * f * 1.1f)
                    capPath.lineTo(px + (w * rx - px) * f * 0.5f, py + ((horizon - h * rh) - py) * f * 0.8f)
                    capPath.lineTo(px + (w * rx - px) * f, py + ((horizon - h * rh) - py) * f)
                    capPath.close()
                }
            }
            caps = capPath
            near.moveTo(0f, h)
            val steps = 30
            for (s in 0..steps) {
                val x = w * s / steps
                val y = horizon + h * (0.03f - 0.05f * sin(s * 0.35f + 0.5f))
                near.lineTo(x, y)
                if (rnd(s, 41) > 0.35f) {
                    val th = h * (0.03f + rnd(s, 42) * 0.035f)
                    trees.moveTo(x - th * 0.22f, y)
                    trees.lineTo(x, y - th)
                    trees.lineTo(x + th * 0.22f, y)
                    trees.close()
                }
            }
            near.lineTo(w, h)
            near.close()
        }
    }
    return Land(far, near, trees, caps)
}

private fun DrawScope.drawLandscape(
    land: Land, terrain: Terrain, kind: SceneKind, isDay: Boolean, snowy: Boolean, w: Float, h: Float, horizon: Float,
) {
    val dim = if (isDay) 0f else 0.55f
    val farColor = when (terrain) {
        Terrain.MOUNTAINS -> lerp(Color(0xFF4A5A6E), Color(0xFF0B111B), dim)
        else -> lerp(Color(0xFF1C2834), Color(0xFF070B12), dim)
    }
    // Dunst über dem Horizont
    drawRect(
        Brush.verticalGradient(listOf(Color(0x00FFFFFF), Color(0x1FDCE6F0), Color(0x00FFFFFF)), startY = horizon - h * 0.16f, endY = horizon + h * 0.04f),
        topLeft = Offset(0f, horizon - h * 0.16f), size = Size(w, h * 0.2f),
    )
    drawPath(land.far, farColor)
    land.caps?.let { if (snowy || kind == SceneKind.SNOW || terrain == Terrain.MOUNTAINS) drawPath(it, lerp(Color(0xFFE7EEF6), Color(0xFF55606E), dim)) }
    val ground = when {
        snowy -> listOf(lerp(Color(0xFF9AAABC), Color(0xFF2A3442), dim), lerp(Color(0xFF6E7F93), Color(0xFF161D28), dim))
        kind == SceneKind.RAIN || kind == SceneKind.STORM -> listOf(lerp(Color(0xFF2A3A34), Color(0xFF0B110F), dim), lerp(Color(0xFF16211D), Color(0xFF06090A), dim))
        else -> listOf(lerp(Color(0xFF2F4A35), Color(0xFF0B130E), dim), lerp(Color(0xFF1A2A1F), Color(0xFF060A08), dim))
    }
    drawPath(land.near, Brush.verticalGradient(ground, startY = horizon - h * 0.05f, endY = h))
    if (snowy) {
        // Leichter Glanz auf der Schneedecke
        drawRect(
            Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x00FFFFFF)), startY = horizon, endY = horizon + h * 0.12f),
            topLeft = Offset(0f, horizon), size = Size(w, h * 0.12f),
        )
    }
    val treeColor = lerp(Color(0xFF141C26), Color(0xFF05080D), dim)
    if (terrain == Terrain.FLAT) {
        drawPath(land.trees, treeColor, style = Stroke(width = 1.6f * density, cap = StrokeCap.Round))
    } else {
        drawPath(land.trees, treeColor)
    }
}

// ---- Niederschlag -------------------------------------------------------------------------------

private class Particle(val x: Float, val y: Float, val size: Float, val speed: Int, val phase: Float, val snow: Boolean)

private object Particles {
    fun make(kind: SceneKind, c: WeatherCondition): List<Particle> {
        val snowCount = when (c) {
            SNOW_HEAVY -> 170
            SNOW -> 120
            SNOW_SHOWERS -> 95
            SNOW_LIGHT -> 90
            else -> 0
        }
        val rainCount = when (c) {
            RAIN_HEAVY -> 150
            RAIN -> 110
            RAIN_SHOWERS -> 90
            RAIN_LIGHT, FREEZING_RAIN -> 70
            DRIZZLE -> 45
            THUNDERSTORM, HAIL -> 140
            else -> 0
        }
        return when (kind) {
            SceneKind.SNOW -> List(snowCount) { i -> snow(i) }
            SceneKind.RAIN, SceneKind.STORM -> List(rainCount) { i -> rain(i) } +
                if (c == HAIL) List(25) { i -> Particle(rnd(i, 61), rnd(i, 62), 2.2f + rnd(i, 63) * 1.4f, 18 + i % 6, rnd(i, 64), true) } else emptyList()
            SceneKind.SLEET -> List(55) { i -> rain(i) } + List(55) { i -> snow(i + 500) }
            else -> emptyList()
        }
    }

    private fun snow(i: Int) = Particle(
        x = rnd(i, 51), y = rnd(i, 52), size = 1.2f + rnd(i, 53) * rnd(i, 54) * 3.2f,
        speed = 4 + (i % 6), phase = rnd(i, 55), snow = true,
    )

    private fun rain(i: Int) = Particle(
        x = rnd(i, 56), y = rnd(i, 57), size = 0.6f + rnd(i, 58) * 0.9f,
        speed = 38 + (i % 22), phase = rnd(i, 59), snow = false,
    )
}

private fun DrawScope.drawParticles(ps: List<Particle>, w: Float, h: Float, t: Float, wind: Float) {
    if (ps.isEmpty()) return
    val d = density
    val rainColor = Color(0xFFB4D2EE)
    ps.forEach { p ->
        val prog = (p.y + t * p.speed) % 1f
        if (p.snow) {
            val y = prog * (h + 20 * d) - 10 * d
            val sway = sin((t * p.speed * 0.8f + p.phase) * 2f * PI.toFloat()) * 9f * d
            val x = ((p.x * w + sway + wind * prog * w * 0.18f) % w + w) % w
            val near = p.size / 4.4f
            val r = p.size * d
            if (p.size > 3.5f) {
                // Nahe, unscharfe Flocke (Bokeh) – zwei Kreise statt Verlauf (keine Objekte pro Bild)
                drawCircle(Color.White.copy(alpha = 0.16f), r * 1.9f, Offset(x, y))
                drawCircle(Color.White.copy(alpha = 0.45f), r * 1.1f, Offset(x, y))
            } else {
                drawCircle(Color.White.copy(alpha = 0.45f + 0.5f * near), r, Offset(x, y))
            }
        } else {
            val len = (12f + p.size * 12f) * d
            val y = prog * (h + len) - len
            val slant = len * (0.18f + 0.3f * abs(wind)) * (if (wind < 0) -1f else 1f)
            val x = ((p.x * w + slant * prog * 6f) % w + w) % w
            drawLine(
                rainColor.copy(alpha = 0.18f + 0.3f * p.size),
                Offset(x, y), Offset(x + slant, y + len), strokeWidth = (0.8f + p.size * 0.6f) * d, cap = StrokeCap.Round,
            )
        }
    }
}

private class FogBand(val y: Float, val bandH: Float, val brush: Brush)

private fun fogBrushes(w: Float, h: Float): List<FogBand> = List(6) { i ->
    val y = h * (0.35f + i * 0.09f)
    val bandH = h * (0.08f + 0.02f * (i % 3))
    FogBand(y, bandH, Brush.radialGradient(listOf(Color(0x59D7DEE6), Color(0x00D7DEE6)), center = Offset(w * 0.5f, y), radius = w * 0.6f))
}

private fun DrawScope.drawFog(bands: List<FogBand>, w: Float, h: Float, t: Float) {
    bands.forEachIndexed { i, b ->
        val dx = sin((t * (1 + i % 2) + i * 0.17f) * 2f * PI.toFloat()) * w * 0.08f
        translate(left = dx) {
            drawOval(b.brush, topLeft = Offset(-w * 0.15f, b.y - b.bandH / 2), size = Size(w * 1.3f, b.bandH))
        }
    }
}

private fun DrawScope.drawWindStreaks(w: Float, h: Float, t: Float) {
    val d = density
    for (i in 0 until 9) {
        val y = h * (0.15f + rnd(i, 71) * 0.6f)
        val len = w * (0.12f + rnd(i, 72) * 0.15f)
        val x = ((rnd(i, 73) + t * (8 + i % 5)) % 1f) * (w + len) - len
        drawLine(
            Brush.horizontalGradient(listOf(Color(0x00E6EEF6), Color(0x66E6EEF6), Color(0x00E6EEF6)), startX = x, endX = x + len),
            Offset(x, y), Offset(x + len, y - len * 0.04f), strokeWidth = 1.4f * d, cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawLightning(f: Float, w: Float, h: Float, horizon: Float) {
    val on = f < 0.025f || f in 0.06f..0.085f
    if (!on) return
    drawRect(Color.White.copy(alpha = 0.22f))
    val x0 = w * 0.62f
    val p = Path().apply {
        moveTo(x0, h * 0.18f)
        lineTo(x0 - w * 0.04f, h * 0.36f)
        lineTo(x0 + w * 0.01f, h * 0.38f)
        lineTo(x0 - w * 0.05f, h * 0.58f)
        lineTo(x0 - w * 0.015f, h * 0.6f)
        lineTo(x0 - w * 0.07f, horizon)
    }
    drawPath(p, Color(0xFFFFF6C8), style = Stroke(width = 2.2f * density, cap = StrokeCap.Round))
    drawPath(p, Color(0x66FFF6C8), style = Stroke(width = 7f * density, cap = StrokeCap.Round))
}

/** Deterministische Pseudozufallszahl 0..1 (stabil über Frames und Neustarts). */
private fun rnd(i: Int, salt: Int): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0x7fffffff) / 2147483647f
}

@Suppress("unused")
private fun angle(deg: Double) = Offset(cos(deg * PI / 180).toFloat(), sin(deg * PI / 180).toFloat())
