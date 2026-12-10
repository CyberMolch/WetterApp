package de.wetterapp.mobile.ui.pollen

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.domain.Feature
import de.wetterapp.mobile.domain.Fmt
import de.wetterapp.mobile.domain.PollenConcentrationScale
import de.wetterapp.mobile.domain.PollenData
import de.wetterapp.mobile.domain.PollenEntry
import de.wetterapp.mobile.domain.PollenLevel
import de.wetterapp.mobile.domain.PollenScale
import de.wetterapp.mobile.domain.PollenType
import de.wetterapp.mobile.domain.ProviderOptions
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.AutoText
import de.wetterapp.mobile.ui.components.ChoiceDialog
import de.wetterapp.mobile.ui.components.FlowerArt
import de.wetterapp.mobile.ui.components.LoadingBox
import de.wetterapp.mobile.ui.components.MessageCard
import de.wetterapp.mobile.ui.components.NavRow
import de.wetterapp.mobile.ui.components.ScaleBar
import de.wetterapp.mobile.ui.components.ScreenCard
import de.wetterapp.mobile.ui.components.SectionTitle
import de.wetterapp.mobile.ui.components.SubScreen
import de.wetterapp.mobile.ui.components.SwitchRow
import de.wetterapp.mobile.ui.components.ThinDivider
import de.wetterapp.mobile.ui.home.pollenAdvice
import de.wetterapp.mobile.ui.home.pollenColor
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WType
import kotlin.math.roundToInt

@Composable
fun PollenScreen(vm: MainViewModel) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val pollen = state.pollen.data
    var expanded by remember { mutableStateOf<PollenType?>(null) }
    var providerDialog by remember { mutableStateOf(false) }
    var thresholdDialog by remember { mutableStateOf(false) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.setPollenNotifications(granted) }
    }

    SubScreen(title = "Pollenflug", subtitle = state.place?.title, onBack = null) {
        if (pollen == null) {
            item {
                when {
                    state.pollen.loading -> LoadingBox()
                    else -> MessageCard(
                        state.pollen.error ?: "Für diesen Ort ist keine kostenlose Pollenvorhersage verfügbar.",
                        actionLabel = "Erneut", onAction = { vm.refresh(true) },
                    )
                }
            }
        } else {
            val today = pollen.today
            item {
                ScreenCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FlowerArt(Modifier.width(52.dp).height(64.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            val max = today?.maxLevel
                            Text("Heute", style = WType.Caption)
                            AutoText(
                                "${(max?.shortLabel ?: "Keine Angabe").uppercase()} (${String.format(java.util.Locale.ROOT, "%.1f", max?.appIndex ?: 0.0)} / 10)",
                                WType.PollenLevel.copy(color = pollenColor(max), fontSize = 18.sp), minSize = 12.sp,
                            )
                            ScaleBar(WColors.PollenScale, ((max?.appIndex ?: 0.0) / 10.0).toFloat())
                            Text(pollenAdvice(max), style = WType.Meta)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Region: ${pollen.regionName ?: "–"} • Quelle: ${pollen.providerName}" +
                            (pollen.issuedAt?.let { " • Stand: $it" } ?: ""),
                        style = WType.Caption,
                    )
                }
            }
            item { SectionTitle("Belastung je Pollenart") }
            item {
                ScreenCard {
                    // Kopfzeile mit Tagen
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        pollen.days.forEach { d ->
                            Text(d.label, style = WType.Caption, textAlign = TextAlign.Center, modifier = Modifier.width(74.dp))
                        }
                    }
                    PollenType.entries.forEachIndexed { i, type ->
                        if (i > 0) ThinDivider()
                        Column(Modifier.fillMaxWidth().clickable { expanded = if (expanded == type) null else type }.padding(vertical = 7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(type.label, style = WType.Row, modifier = Modifier.weight(1f))
                                pollen.days.forEach { d ->
                                    LevelCell(d.entries.firstOrNull { it.type == type }, pollen.scale, Modifier.width(74.dp))
                                }
                            }
                            if (expanded == type) {
                                Spacer(Modifier.height(4.dp))
                                Text(type.seasonInfo, style = WType.Caption)
                                if (pollen.scale == PollenScale.CAMS_CONCENTRATION) {
                                    val desc = PollenConcentrationScale.describe(type)
                                    Text(if (desc.isNotEmpty()) "App-Einstufung: $desc" else "Diese Art liefert das CAMS-Modell nicht.", style = WType.Caption)
                                }
                            }
                        }
                    }
                }
            }
            item { SectionTitle("Skala") }
            item { ScaleExplanation(pollen) }
        }
        item { SectionTitle("Einstellungen") }
        item {
            ScreenCard {
                NavRow("Pollenquelle", value = settings.pollenProvider.displayName, icon = AppIcons.Tulip) { providerDialog = true }
                ThinDivider()
                SwitchRow(
                    "Pollenbenachrichtigung",
                    settings.pollenNotifications,
                    onChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else vm.updateSettings { it.setPollenNotifications(on) }
                    },
                    subtitle = "Einmal täglich, wenn eine Art die Schwelle erreicht (Hintergrundaktualisierung, nicht in Echtzeit)",
                )
                NavRow(
                    "Schwelle",
                    value = PollenLevel.fromAppIndex(settings.pollenThreshold.toDouble()).label,
                ) { thresholdDialog = true }
            }
        }
    }

    if (providerDialog) {
        ChoiceDialog(
            title = "Pollenquelle", options = ProviderOptions.pollen, selected = settings.pollenProvider,
            label = { it.displayName }, description = { ProviderOptions.description(it, Feature.POLLEN) },
            onSelect = { vm.setProvider("pollen", it) }, onDismiss = { providerDialog = false },
        )
    }
    if (thresholdDialog) {
        val levels = listOf(PollenLevel.LOW, PollenLevel.LOW_MEDIUM, PollenLevel.MEDIUM, PollenLevel.MEDIUM_HIGH, PollenLevel.HIGH)
        ChoiceDialog(
            title = "Benachrichtigen ab", options = levels,
            selected = PollenLevel.fromAppIndex(settings.pollenThreshold.toDouble()),
            label = { "${it.label} (DWD ${it.dwdLabel})" },
            onSelect = { l -> vm.updateSettings { it.setPollenThreshold(l.appIndex.roundToInt()) } },
            onDismiss = { thresholdDialog = false },
        )
    }
}

/** Farbige Zelle: 6 Segmente (DWD 0-1 … 3) + Textlabel. */
@Composable
private fun LevelCell(entry: PollenEntry?, scale: PollenScale, modifier: Modifier) {
    Column(modifier.padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val level = entry?.level
        if (entry == null || !entry.available || level == null) {
            Text("k. A.", style = WType.Caption)
            return@Column
        }
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val segments = 6
            val gap = 2.dp.toPx()
            val w = (size.width - gap * (segments - 1)) / segments
            val filled = (level.dwdValue * 2).roundToInt()
            for (i in 0 until segments) {
                val c = if (i < filled) pollenColor(PollenLevel.entries[i + 1]) else WColors.Track
                drawRoundRect(c, Offset(i * (w + gap), 0f), Size(w, size.height), CornerRadius(2.dp.toPx()))
            }
        }
        Spacer(Modifier.height(2.dp))
        val txt = if (scale == PollenScale.CAMS_CONCENTRATION && entry.concentration != null)
            "${entry.concentration.roundToInt()}/m³" else level.shortLabel
        AutoText(txt, WType.Caption.copy(color = pollenColor(level)), minSize = 7.sp)
    }
}

@Composable
private fun ScaleExplanation(pollen: PollenData) {
    ScreenCard {
        ScaleBar(WColors.PollenScale, null)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("keine", "gering", "mittel", "hoch").forEach { Text(it, style = WType.Caption) }
        }
        Spacer(Modifier.height(6.dp))
        if (pollen.scale == PollenScale.DWD_INDEX) {
            Text(
                "Quelle der Belastungsstufen ist der Pollenflug-Gefahrenindex des DWD (0, 0-1, 1, 1-2, 2, 2-3, 3). " +
                    "Die Angabe „x / 10“ ist ein app-eigener Index: DWD-Stufe × 10 ÷ 3 (z. B. 1-2 → 5,0 / 10). " +
                    "Die Zuordnung zur DWD-Teilregion erfolgt über Bundesland und Nähe.",
                style = WType.Caption,
            )
        } else {
            Text(
                "Quelle sind Modellwerte des Copernicus-Dienstes (CAMS) in Pollen pro m³. Die Einstufung in Stufen und der Index „x / 10“ " +
                    "sind eine app-eigene Näherung. Hasel, Esche und Roggen liefert das Modell nicht.",
                style = WType.Caption,
            )
        }
        Text(pollen.attribution, style = WType.Caption)
        pollen.nextUpdate?.let { Text("Nächste Aktualisierung: $it", style = WType.Caption) }
    }
}
