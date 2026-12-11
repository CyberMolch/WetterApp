package de.wetterapp.mobile.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.theme.LocalAnimationsEnabled
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WDims
import de.wetterapp.mobile.ui.theme.WType

/** Karte im Stil der Vorlage: schiefergrauer Verlauf, feiner heller Rahmen, 16 dp Rundung. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(WDims.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(WDims.CardShape)
            .background(Brush.verticalGradient(listOf(WColors.CardTop.copy(alpha = 0.94f), WColors.CardBottom.copy(alpha = 0.94f))))
            .border(BorderStroke(WDims.Border, Brush.verticalGradient(listOf(WColors.CardBorder, WColors.CardBorderSoft))), WDims.CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Kopfzeile einer Karte: Icon + GROSSBUCHSTABEN-Titel (+ optional "Details >"). */
@Composable
fun CardHeader(icon: ImageVector, title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().height(22.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = WColors.TextSecondary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        AutoText(title.uppercase(), WType.CardHeader, Modifier.weight(1f), minSize = 8.sp)
        if (action != null) {
            Row(
                Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = onAction != null) { onAction?.invoke() }.padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, style = WType.Link)
                Icon(AppIcons.ChevronRight, null, tint = WColors.TextLink, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/**
 * Sanftes Einblenden beim ersten Erscheinen (leicht von unten, zeitversetzt nach [index]).
 * Wird pro Element nur einmal abgespielt und entfällt, wenn Animationen aus sind.
 */
@Composable
fun Modifier.appear(index: Int): Modifier {
    if (!LocalAnimationsEnabled.current) return this
    var shown by rememberSaveable { mutableStateOf(false) }
    val p by animateFloatAsState(
        if (shown) 1f else 0f,
        tween(480, delayMillis = 70 * index, easing = FastOutSlowInEasing), label = "appear",
    )
    LaunchedEffect(Unit) { shown = true }
    return this.graphicsLayer {
        alpha = p
        translationY = (1f - p) * 22.dp.toPx()
    }
}

/** Interpoliert eine Farbskala (z. B. Pollen grün→rot) an Position [t] ∈ 0..1. */
fun scaleColor(colors: List<Color>, t: Float): Color {
    if (colors.isEmpty()) return Color.White
    val x = t.coerceIn(0f, 1f) * (colors.size - 1)
    val i = x.toInt().coerceAtMost(colors.size - 2).coerceAtLeast(0)
    return if (colors.size == 1) colors[0] else lerp(colors[i], colors[i + 1], x - i)
}

/** Farbbalken mit Marker (Pollen-/Luftqualitätsskala). [position] 0..1, null = kein Marker. */
@Composable
fun ScaleBar(colors: List<Color>, position: Float?, modifier: Modifier = Modifier, height: Dp = 7.dp) {
    // Marker gleitet beim Erscheinen von links an seine Position.
    val animate = LocalAnimationsEnabled.current
    val anim = remember { Animatable(if (animate) 0f else (position ?: 0f)) }
    LaunchedEffect(position, animate) {
        if (position == null) return@LaunchedEffect
        if (animate) anim.animateTo(position, tween(900, easing = FastOutSlowInEasing)) else anim.snapTo(position)
    }
    Canvas(modifier.fillMaxWidth().height(height + 8.dp)) {
        val barH = height.toPx()
        val top = (size.height - barH) / 2
        drawRoundRect(
            Brush.horizontalGradient(colors), topLeft = Offset(0f, top), size = Size(size.width, barH),
            cornerRadius = CornerRadius(barH / 2),
        )
        if (position != null) {
            val x = (anim.value.coerceIn(0f, 1f) * size.width).coerceIn(3.dp.toPx(), size.width - 3.dp.toPx())
            val mw = 4.5.dp.toPx()
            drawRoundRect(Color(0xFF0E1A2B), Offset(x - mw / 2 - 1.5.dp.toPx(), 0f), Size(mw + 3.dp.toPx(), size.height), CornerRadius(3.dp.toPx()))
            drawRoundRect(Color.White, Offset(x - mw / 2, 1.5.dp.toPx()), Size(mw, size.height - 3.dp.toPx()), CornerRadius(2.dp.toPx()))
        }
    }
}

/** Temperaturbalken der Mehrtagesvorhersage. */
@Composable
fun TempRangeBar(
    min: Double?,
    max: Double?,
    globalMin: Double,
    globalMax: Double,
    modifier: Modifier = Modifier,
    current: Double? = null,
    progress: Float = 1f,
) {
    Canvas(modifier.height(10.dp)) {
        val h = 5.dp.toPx()
        val top = (size.height - h) / 2
        drawRoundRect(WColors.Track, Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))
        if (min == null || max == null) return@Canvas
        val span = (globalMax - globalMin).takeIf { it > 0.1 } ?: 1.0
        fun pos(v: Double) = ((v - globalMin) / span).toFloat().coerceIn(0f, 1f)
        // Balken wächst beim Erscheinen aus seiner Mitte heraus auf volle Breite.
        val fullX0 = pos(min) * size.width
        val fullX1 = (pos(max) * size.width).coerceAtLeast(fullX0 + h)
        val mid = (fullX0 + fullX1) / 2f
        val x0 = mid - (mid - fullX0) * progress
        val x1 = (mid + (fullX1 - mid) * progress).coerceAtLeast(x0 + h * progress.coerceAtLeast(0.01f))
        // Farben nach absoluter Temperatur: -10 °C blau … +30 °C orange
        fun tempColor(t: Double) = scaleColor(WColors.TempScale, ((t + 10.0) / 40.0).toFloat())
        drawRoundRect(
            Brush.horizontalGradient(listOf(tempColor(min), tempColor((min + max) / 2), tempColor(max)), startX = x0, endX = x1),
            Offset(x0, top), Size(x1 - x0, h), CornerRadius(h / 2),
        )
        if (current != null && progress > 0.95f) {
            val cx = pos(current) * size.width
            drawCircle(Color(0xFF0E1A2B), size.height * 0.5f, Offset(cx, size.height / 2))
            drawCircle(Color.White, size.height * 0.36f, Offset(cx, size.height / 2))
            drawCircle(Color(0xFF0E1A2B), size.height * 0.14f, Offset(cx, size.height / 2))
        }
    }
}

@Composable
fun ThinDivider(modifier: Modifier = Modifier, color: Color = WColors.Divider) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun VerticalDivider(modifier: Modifier = Modifier) {
    Box(modifier.width(1.dp).height(22.dp).background(WColors.Divider))
}

/** Gerundete Pille (z. B. "Höchst / Tiefst" oder "Skigebiet"). */
@Composable
fun Pill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Brush.verticalGradient(listOf(WColors.PillTop, WColors.PillBottom)))
            .border(1.dp, WColors.PillBorder, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Gemeinsames Gerüst für Detailseiten: Hintergrund, Kopfzeile mit Zurück, scrollbarer Inhalt. */
@Composable
fun SubScreen(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomPadding: Dp = 90.dp,
    content: LazyListScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().background(WColors.background)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            // Platz für Navigationsleiste + Systemleiste, damit das letzte Element frei lesbar bleibt
            contentPadding = PaddingValues(bottom = bottomPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(WDims.CardGap),
        ) {
            item {
                Column(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            IconCircleButton(AppIcons.ArrowBack, "Zurück", onBack)
                        } else Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f).padding(start = 6.dp)) {
                            Text(title, style = WType.ScreenTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (subtitle != null) Text(subtitle, style = WType.Subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        actions()
                    }
                    ThinDivider(color = WColors.HeaderDivider.copy(alpha = 0.6f))
                }
            }
            content()
        }
    }
}

@Composable
fun IconCircleButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = WColors.TextPrimary, size: Dp = 40.dp) {
    Box(
        modifier.size(size).clip(CircleShape).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** Abschnittsüberschrift innerhalb von Detailseiten. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, uppercase: Boolean = true) {
    Text(if (uppercase) text.uppercase() else text, style = WType.Section, modifier = modifier.padding(horizontal = WDims.ScreenPadding + 4.dp).padding(top = 6.dp))
}

/** Bildschirmbreite Karte mit Standardrändern. */
@Composable
fun ScreenCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier.fillMaxWidth().padding(horizontal = WDims.ScreenPadding), onClick = onClick, padding = PaddingValues(14.dp), content = content)
}

/** Label/Wert-Zeile. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = WColors.TextPrimary) {
    Row(modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = WType.Body.copy(color = WColors.TextSecondary), modifier = Modifier.weight(1f))
        Text(value, style = WType.RowBold.copy(color = valueColor))
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier, text: String = "Lade Daten …") {
    Row(modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = WColors.Accent)
        Spacer(Modifier.width(10.dp))
        Text(text, style = WType.Meta)
    }
}

/** Fehler-/Hinweiskarte mit optionaler Wiederholen-Aktion. */
@Composable
fun MessageCard(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = AppIcons.Info,
    tint: Color = WColors.TextSecondary,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    ScreenCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = WType.Body, modifier = Modifier.weight(1f))
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) { Text(actionLabel, color = WColors.Accent) }
            }
        }
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WType.Row)
            if (subtitle != null) Text(subtitle, style = WType.Caption)
        }
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = WColors.Accent, checkedThumbColor = Color.White, uncheckedTrackColor = WColors.Track),
        )
    }
}

@Composable
fun NavRow(title: String, value: String? = null, icon: ImageVector? = null, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = WColors.AccentLight, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = WType.Row)
            if (subtitle != null) Text(subtitle, style = WType.Caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (value != null) Text(value, style = WType.Link, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
        Icon(AppIcons.ChevronRight, null, tint = WColors.TextTertiary, modifier = Modifier.size(18.dp))
    }
}

/** Auswahldialog mit Radiobuttons. */
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    description: ((T) -> String?)? = null,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(WColors.CardTop).border(1.dp, WColors.CardBorder, RoundedCornerShape(20.dp)).padding(18.dp),
        ) {
            Text(title, style = WType.Title)
            Spacer(Modifier.height(8.dp))
            options.forEach { o ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onSelect(o); onDismiss() }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = o == selected, onClick = { onSelect(o); onDismiss() }, colors = RadioButtonDefaults.colors(selectedColor = WColors.Accent))
                    Column(Modifier.weight(1f)) {
                        Text(label(o), style = WType.Row)
                        description?.invoke(o)?.let { Text(it, style = WType.Caption) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Abbrechen", color = WColors.Accent) }
            }
        }
    }
}

@Composable
fun BottomInsetSpacer(extra: Dp = 0.dp) {
    Column {
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        Spacer(Modifier.height(extra))
    }
}

/** Kleiner farbiger Statuspunkt. */
@Composable
fun Dot(color: Color, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}
