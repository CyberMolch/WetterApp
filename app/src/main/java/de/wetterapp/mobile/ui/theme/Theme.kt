package de.wetterapp.mobile.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wetterapp.mobile.R

/**
 * Zentrale Design-Tokens, abgeleitet aus der Referenzvorlage (Pixelmessung, 1 dp ≈ 3 px).
 * Bitte Farben/Abstände nur hier ändern.
 */
object WColors {
    // Hintergrundverlauf (oben rechts hell-blau → unten links dunkel-navy)
    val BgTopRight = Color(0xFF1D4260)
    val BgMid = Color(0xFF112D48)
    val BgLow = Color(0xFF0C1C31)
    val BgBottom = Color(0xFF091224)

    // Karten
    val CardTop = Color(0xFF1C2D45)
    val CardBottom = Color(0xFF162337)
    val CardBorder = Color(0xFF3B4F68)
    val CardBorderSoft = Color(0xFF2C3D53)
    val CellFill = Color(0xFF2B3C51)
    val CellBorder = Color(0xFF4F6075)
    val CellNowFill = Color(0xFF384B5F)
    val CellNowBorder = Color(0xFF71859A)
    val Divider = Color(0xFF2A394D)
    val HeaderDivider = Color(0xFF3A5671)
    val Track = Color(0xFF243246)

    // Text
    val TextPrimary = Color(0xFFF4F8FC)
    val TextSecondary = Color(0xFFB4C2D1)
    val TextTertiary = Color(0xFF8D9DB0)
    val TextLink = Color(0xFF9CB6CD)
    val TextSource = Color(0xFFA2BCD3)

    // Akzente
    val Accent = Color(0xFF4FB3F6)
    val AccentLight = Color(0xFF68C7EB)
    val Curve = Color(0xFF6CC0F4)
    val CurvePoint = Color(0xFF80D8F8)
    val HighRed = Color(0xFFF85449)
    val LowBlue = Color(0xFF4EA4ED)
    val LowTempText = Color(0xFF5AAEF5)
    val Pin = Color(0xFF4CB8F0)
    val PollenGreen = Color(0xFF73C97A)
    val Drop = Color(0xFF66B7F0)
    val Leaf = Color(0xFF6CC474)
    val Sun = Color(0xFFF7C443)
    val LiveRed = Color(0xFFFF4C47)

    // Pille (Höchst/Tiefst)
    val PillTop = Color(0xFF2A4562)
    val PillBottom = Color(0xFF213850)
    val PillBorder = Color(0xFF4E6881)

    // Navigationsleiste
    val NavBg = Color(0xFF1B283B)
    val NavBorder = Color(0xFF3D4C60)
    val NavSelectedTop = Color(0xFF29506B)
    val NavSelectedBottom = Color(0xFF12324B)
    val NavIndicator = Color(0xFF68C7EB)
    val NavUnselected = Color(0xFF8593A3)

    // Skalen
    val PollenScale = listOf(Color(0xFF4AC467), Color(0xFF8BC244), Color(0xFFF0C230), Color(0xFFF98439), Color(0xFFF94247))
    val TempScale = listOf(Color(0xFF54A8F2), Color(0xFF5EBFC7), Color(0xFF79C99C), Color(0xFFC6CB5A), Color(0xFFF4C13C), Color(0xFFFC9630))
    val WarningColors = mapOf(1 to Color(0xFFF0D23C), 2 to Color(0xFFF59A2E), 3 to Color(0xFFE9443A), 4 to Color(0xFFA24BC8), 0 to Color(0xFF8D9DB0))

    val background: Brush
        get() = Brush.linearGradient(
            colors = listOf(BgTopRight, BgMid, BgLow, BgBottom),
            start = Offset(Float.POSITIVE_INFINITY, 0f),
            end = Offset(0f, Float.POSITIVE_INFINITY),
        )
}

/** Animationen aktiv? (Einstellung der App und Systemeinstellung „Animationen entfernen“). */
val LocalAnimationsEnabled = androidx.compose.runtime.staticCompositionLocalOf { true }

object WDims {
    val ScreenPadding = 14.dp
    val CardRadius = 16.dp
    val CardPadding = 10.dp
    val CardGap = 10.dp
    val CellRadius = 10.dp
    val Border = 1.dp
    val NavHeight = 62.dp
    val CardShape = RoundedCornerShape(CardRadius)
    val CellShape = RoundedCornerShape(CellRadius)
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

object WType {
    private val base = TextStyle(fontFamily = Inter, color = WColors.TextPrimary)
    val Temperature = base.copy(fontSize = 47.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp, lineHeight = 50.sp)
    val Condition = base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
    val Title = base.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
    val Subtitle = base.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, color = WColors.TextTertiary, lineHeight = 14.sp)
    val Pill = base.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
    val Meta = base.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal, color = WColors.TextSecondary, lineHeight = 15.sp)
    val CardHeader = base.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, lineHeight = 15.sp)
    val Link = base.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal, color = WColors.TextLink, lineHeight = 14.sp)
    val CellTime = base.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = WColors.TextSecondary, lineHeight = 13.sp)
    val CellTemp = base.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
    val CellTimeLarge = base.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = WColors.TextSecondary, lineHeight = 15.sp)
    val CellTempLarge = base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
    val CellSmallLarge = base.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = WColors.Curve, lineHeight = 14.sp)
    val SnowBigLarge = base.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
    val CellSmall = base.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium, color = WColors.Curve, lineHeight = 13.sp)
    val SnowBig = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
    val SnowUnit = base.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium, lineHeight = 14.sp)
    val PollenLevel = base.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = WColors.PollenGreen, lineHeight = 19.sp)
    val Body = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 15.sp)
    val BodyLarge = base.copy(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 19.sp)
    val Row = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp)
    val RowBold = base.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
    val Strip = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp)
    val NavLabel = base.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium, lineHeight = 12.sp)
    val ScreenTitle = base.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 25.sp)
    val Section = base.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = WColors.TextSecondary, letterSpacing = 0.4.sp)
    val Caption = base.copy(fontSize = 10.5.sp, color = WColors.TextTertiary, lineHeight = 13.sp)
    val ValueLarge = base.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)

    // Design 1.0b: Aktuelles Wetter über animierter Szene
    private val heroShadow = androidx.compose.ui.graphics.Shadow(Color(0xA6000000), Offset(0f, 3f), 10f)
    val HeroLabel = base.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = WColors.TextSecondary, letterSpacing = 0.8.sp, shadow = heroShadow)
    val TemperatureHero = base.copy(
        fontSize = 66.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp, lineHeight = 70.sp,
        brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE4ECF5), Color(0xFFB7C7D9))),
        shadow = androidx.compose.ui.graphics.Shadow(Color(0x8C0A1628), Offset(0f, 4f), 16f),
    )
    val ConditionHero = base.copy(fontSize = 21.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp, shadow = heroShadow)
    val HeroMeta = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = WColors.TextSecondary, lineHeight = 20.sp, shadow = heroShadow)
    val Brand = base.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
    val PlaceTitle = base.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
    val StatusLine = base.copy(fontSize = 11.5.sp, color = WColors.TextSecondary, lineHeight = 15.sp, shadow = heroShadow)
}

@Composable
fun WetterTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = WColors.Accent,
        onPrimary = Color(0xFF06243A),
        secondary = WColors.AccentLight,
        background = WColors.BgBottom,
        onBackground = WColors.TextPrimary,
        surface = WColors.CardBottom,
        onSurface = WColors.TextPrimary,
        surfaceVariant = WColors.CellFill,
        onSurfaceVariant = WColors.TextSecondary,
        outline = WColors.CardBorder,
        error = WColors.HighRed,
        surfaceContainerHigh = WColors.CardTop,
        surfaceContainer = WColors.CardBottom,
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography.let { t ->
            t.copy(
                bodyLarge = t.bodyLarge.copy(fontFamily = Inter),
                bodyMedium = t.bodyMedium.copy(fontFamily = Inter),
                bodySmall = t.bodySmall.copy(fontFamily = Inter),
                titleLarge = t.titleLarge.copy(fontFamily = Inter),
                titleMedium = t.titleMedium.copy(fontFamily = Inter),
                titleSmall = t.titleSmall.copy(fontFamily = Inter),
                labelLarge = t.labelLarge.copy(fontFamily = Inter),
                labelMedium = t.labelMedium.copy(fontFamily = Inter),
                labelSmall = t.labelSmall.copy(fontFamily = Inter),
                headlineSmall = t.headlineSmall.copy(fontFamily = Inter),
            )
        },
        content = content,
    )
}
