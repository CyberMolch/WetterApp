package de.wetterapp.mobile.ui.more

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.graphics.Color
import de.wetterapp.mobile.ui.components.IconCircleButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.BuildConfig
import de.wetterapp.mobile.data.update.UpdateState
import de.wetterapp.mobile.domain.DashboardTile
import de.wetterapp.mobile.domain.Feature
import de.wetterapp.mobile.domain.MapStyle
import de.wetterapp.mobile.domain.PrecipUnit
import de.wetterapp.mobile.domain.ProviderId
import de.wetterapp.mobile.domain.ProviderOptions
import de.wetterapp.mobile.domain.SnowUnit
import de.wetterapp.mobile.domain.TempUnit
import de.wetterapp.mobile.domain.TileMode
import de.wetterapp.mobile.domain.WindUnit
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.Routes
import de.wetterapp.mobile.ui.components.ChoiceDialog
import de.wetterapp.mobile.ui.components.InfoRow
import de.wetterapp.mobile.ui.components.NavRow
import de.wetterapp.mobile.ui.components.ScreenCard
import de.wetterapp.mobile.ui.components.SectionTitle
import de.wetterapp.mobile.ui.components.SubScreen
import de.wetterapp.mobile.ui.components.SwitchRow
import de.wetterapp.mobile.ui.components.ThinDivider
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WType

@Composable
fun MoreScreen(vm: MainViewModel, onNavigate: (String) -> Unit) {
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val alertCount = state.alerts.data?.alerts?.size ?: 0
    SubScreen("Mehr", onBack = null, subtitle = state.place?.title) {
        item {
            ScreenCard {
                NavRow("Unwetterwarnungen", value = if (alertCount > 0) "$alertCount aktiv" else null, icon = AppIcons.Warning) { onNavigate(Routes.WARNINGS) }
                ThinDivider()
                NavRow("Wettervorhersage", subtitle = "24/48 Stunden, 7/10/14 Tage, Diagramme", icon = AppIcons.Forecast) { onNavigate(Routes.FORECAST) }
                ThinDivider()
                NavRow("Schnee & Wintersport", subtitle = "Schneehöhe, Neuschnee, Skigebiet wählen", icon = AppIcons.Snowflake) { onNavigate(Routes.SNOW) }
                ThinDivider()
                NavRow("Luftqualität", icon = AppIcons.Leaf) { onNavigate(Routes.AIR) }
                ThinDivider()
                NavRow("Sonne & Mond", icon = AppIcons.Moon) { onNavigate(Routes.ASTRO) }
                ThinDivider()
                NavRow("Orte verwalten", subtitle = "Suche, Favoriten, Reihenfolge", icon = AppIcons.Pin) { onNavigate(Routes.locations()) }
            }
        }
        item {
            ScreenCard {
                NavRow("Einstellungen", icon = AppIcons.Settings) { onNavigate(Routes.SETTINGS) }
                ThinDivider()
                NavRow("Datenquellen & Lizenzen", icon = AppIcons.Document) { onNavigate(Routes.info(InfoPage.LICENSES)) }
                ThinDivider()
                NavRow("Datenschutz", icon = AppIcons.Shield) { onNavigate(Routes.info(InfoPage.PRIVACY)) }
                ThinDivider()
                NavRow("Über die App", value = "Version ${BuildConfig.VERSION_NAME}", icon = AppIcons.Info) { onNavigate(Routes.info(InfoPage.ABOUT)) }
            }
        }
    }
}

private enum class Dlg { NONE, WEATHER, RADAR, POLLEN, WARN, REFRESH, TEMP, WIND, PRECIP, SNOW, MAP, SNOWMODE, SUNMODE }

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    var dlg by remember { mutableStateOf(Dlg.NONE) }
    var confirmClear by remember { mutableStateOf(false) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.setWarningNotifications(granted) }
    }

    SubScreen("Einstellungen", onBack, bottomPadding = 24.dp) {
        item { SectionTitle("Allgemein") }
        item {
            ScreenCard {
                SwitchRow("Gerätestandort verwenden", s.useDeviceLocation, { on -> vm.updateSettings { it.setUseDeviceLocation(on) } },
                    subtitle = "Ohne Standort ist die App vollständig über die Ortssuche nutzbar")
                NavRow("Aktualisierungsintervall", value = if (s.refreshMinutes <= 0) "nur manuell" else "${s.refreshMinutes} Min.") { dlg = Dlg.REFRESH }
                NavRow("Standort & Favoriten", icon = null) { onNavigate(Routes.locations()) }
            }
        }
        item { SectionTitle("Wetteranbieter (nur kostenlose Quellen)") }
        item {
            ScreenCard {
                NavRow("Wetter", value = s.weatherProvider.displayName) { dlg = Dlg.WEATHER }
                NavRow("Radar", value = s.radarProvider.displayName) { dlg = Dlg.RADAR }
                NavRow("Pollen", value = s.pollenProvider.displayName) { dlg = Dlg.POLLEN }
                NavRow("Unwetterwarnungen", value = s.warningProvider.displayName) { dlg = Dlg.WARN }
                SwitchRow("Automatischer Anbieterwechsel", s.autoFallback, { on -> vm.updateSettings { it.setAutoFallback(on) } },
                    subtitle = "Bei Ausfall auf eine andere kostenlose Quelle ausweichen")
                ThinDivider()
                Text("Aktuelle Datenquellen", style = WType.CardHeader, modifier = Modifier.padding(top = 8.dp))
                InfoRow("Wetter", state.weather.data?.providerName ?: "–")
                InfoRow("Luftqualität", state.air.data?.providerName ?: "–")
                InfoRow("Pollen", state.pollen.data?.providerName ?: if (state.pollen.unsupported) "nicht verfügbar" else "–")
                InfoRow("Warnungen", state.alerts.data?.providerName?.takeIf { state.alerts.data?.supported == true } ?: "nicht verfügbar")
                InfoRow("Schnee", state.snow.data?.providerName ?: "–")
            }
        }
        item { SectionTitle("Benachrichtigungen") }
        item {
            ScreenCard {
                SwitchRow("Unwetterwarnungen", s.warningNotifications, { on ->
                    if (on && Build.VERSION.SDK_INT >= 33) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else vm.updateSettings { it.setWarningNotifications(on) }
                }, subtitle = "Ab Stufe ${s.warningMinLevel} • im Aktualisierungsintervall, nicht in Echtzeit")
                SwitchRow("Pollenflug", s.pollenNotifications, { on -> vm.updateSettings { it.setPollenNotifications(on) } },
                    subtitle = "Einmal täglich bei Erreichen der Schwelle")
                NavRow("Weitere Optionen", value = null) { onNavigate(Routes.WARNINGS) }
            }
        }
        item { SectionTitle("Einheiten") }
        item {
            ScreenCard {
                NavRow("Temperatur", value = s.tempUnit.symbol) { dlg = Dlg.TEMP }
                NavRow("Windgeschwindigkeit", value = s.windUnit.symbol) { dlg = Dlg.WIND }
                NavRow("Niederschlag", value = s.precipUnit.symbol) { dlg = Dlg.PRECIP }
                NavRow("Schneehöhe", value = s.snowUnit.symbol) { dlg = Dlg.SNOW }
            }
        }
        item { SectionTitle("Darstellung") }
        item {
            ScreenCard {
                Text("Die Gestaltung nach Referenzvorlage ist die Standarddarstellung.", style = WType.Caption)
                SwitchRow(
                    "Animationen & Wettereffekte", s.animations, { on -> vm.updateSettings { it.setAnimations(on) } },
                    subtitle = "Fallender Schnee/Regen, schwebende Wolken, animierte Kurven. Folgt auch der Android-Einstellung „Animationen entfernen“.",
                )
                Text("Startseite anpassen", style = WType.CardHeader, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                Text("Reihenfolge mit den Pfeilen ändern. Schnee erscheint bei „Automatisch“ von November bis April " +
                    "oder wenn Schnee liegt bzw. angesagt ist; „Sonne & UV“ erscheint automatisch, wenn Schnee nicht angezeigt wird.", style = WType.Caption)
                s.tileOrder.forEachIndexed { i, t ->
                    if (i > 0) ThinDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.label, style = WType.Row, modifier = Modifier.weight(1f))
                        if (t.hasMode) {
                            val mode = if (t == DashboardTile.SNOW) s.snowMode else s.sunMode
                            TextButton(onClick = { dlg = if (t == DashboardTile.SNOW) Dlg.SNOWMODE else Dlg.SUNMODE }) {
                                Text(mode.label, color = if (mode == TileMode.OFF) WColors.TextTertiary else WColors.AccentLight)
                            }
                        } else {
                            Switch(
                                checked = t in s.tiles, onCheckedChange = { vm.setTile(t, it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = WColors.Accent, checkedThumbColor = Color.White, uncheckedTrackColor = WColors.Track),
                            )
                        }
                        IconCircleButton(AppIcons.ChevronUp, "${t.label} nach oben", { vm.moveTile(t, -1) }, size = 34.dp,
                            tint = if (i == 0) WColors.Track else WColors.TextSecondary)
                        IconCircleButton(AppIcons.ChevronDown, "${t.label} nach unten", { vm.moveTile(t, 1) }, size = 34.dp,
                            tint = if (i == s.tileOrder.lastIndex) WColors.Track else WColors.TextSecondary)
                    }
                }
                TextButton(onClick = { vm.resetTiles() }) { Text("Startseite zurücksetzen", color = WColors.AccentLight) }
                NavRow("Kartenstil (Radar)", value = s.mapStyle.label) { dlg = Dlg.MAP }
            }
        }
        item { SectionTitle("App-Aktualisierung") }
        item {
            ScreenCard {
                InfoRow("Installierte Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                when (val u = update) {
                    UpdateState.Idle -> Unit
                    UpdateState.Checking -> Text("Prüfe auf Updates …", style = WType.Meta)
                    is UpdateState.UpToDate -> Text("Die App ist aktuell (neueste Version: ${u.latest}).", style = WType.Meta)
                    is UpdateState.Failed -> Text(u.message, style = WType.Meta.copy(color = WColors.Sun))
                    is UpdateState.Available -> {
                        Text("Neue Version ${u.info.versionName} verfügbar", style = WType.RowBold.copy(color = WColors.Leaf))
                        u.info.changelog.forEach { Text("• $it", style = WType.Caption) }
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = { vm.downloadUpdate() }, colors = ButtonDefaults.buttonColors(containerColor = WColors.Accent)) {
                            Text("Herunterladen & installieren")
                        }
                    }
                    is UpdateState.Downloading -> {
                        Text("Lade Version ${u.info.versionName} …", style = WType.Meta)
                        LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), color = WColors.Accent)
                    }
                    is UpdateState.ReadyToInstall -> {
                        Text("Download abgeschlossen. Android fragt nach der Bestätigung der Installation.", style = WType.Meta)
                        TextButton(onClick = { vm.installUpdate() }) { Text("Installation starten", color = WColors.Accent) }
                    }
                }
                if (update !is UpdateState.Downloading) {
                    TextButton(onClick = { vm.checkForUpdate() }) { Text("Nach Updates suchen", color = WColors.AccentLight) }
                }
                Text(
                    "Updates werden aus dem öffentlichen GitHub-Repository geladen, per SHA-256 geprüft und vom Android-Installer " +
                        "nur akzeptiert, wenn sie mit demselben Schlüssel signiert sind. Deine Orte und Einstellungen bleiben erhalten.",
                    style = WType.Caption,
                )
                if (BuildConfig.DEBUG) Text("Hinweis: Debug-Builds können nicht durch Release-Updates ersetzt werden.", style = WType.Caption.copy(color = WColors.Sun))
            }
        }
        item { SectionTitle("Datenschutz & Informationen") }
        item {
            ScreenCard {
                NavRow("Datenschutz") { onNavigate(Routes.info(InfoPage.PRIVACY)) }
                NavRow("Lizenzen und Quellen") { onNavigate(Routes.info(InfoPage.LICENSES)) }
                NavRow("App-Informationen", value = BuildConfig.VERSION_NAME) { onNavigate(Routes.info(InfoPage.ABOUT)) }
                NavRow("Changelog") { onNavigate(Routes.info(InfoPage.CHANGELOG)) }
                TextButton(onClick = { confirmClear = true }) { Text("Zwischenspeicher & Standortverlauf löschen", color = WColors.HighRed) }
                if (confirmClear) {
                    Text("Gespeicherte Wetterdaten und der letzte GPS-Ort werden gelöscht. Favoriten bleiben erhalten.", style = WType.Caption)
                    Row {
                        TextButton(onClick = { vm.clearData(); confirmClear = false }) { Text("Löschen", color = WColors.HighRed) }
                        TextButton(onClick = { confirmClear = false }) { Text("Abbrechen", color = WColors.AccentLight) }
                    }
                }
            }
        }
    }

    when (dlg) {
        Dlg.WEATHER -> ProviderDialog("Wetteranbieter", ProviderOptions.weather, s.weatherProvider, Feature.WEATHER, { vm.setProvider("weather", it) }) { dlg = Dlg.NONE }
        Dlg.RADAR -> ProviderDialog("Radarquelle", ProviderOptions.radar, s.radarProvider, Feature.RADAR, { vm.setProvider("radar", it) }) { dlg = Dlg.NONE }
        Dlg.POLLEN -> ProviderDialog("Pollenquelle", ProviderOptions.pollen, s.pollenProvider, Feature.POLLEN, { vm.setProvider("pollen", it) }) { dlg = Dlg.NONE }
        Dlg.WARN -> ProviderDialog("Warnquelle", ProviderOptions.warnings, s.warningProvider, Feature.WARNINGS, { vm.setProvider("warnings", it) }) { dlg = Dlg.NONE }
        Dlg.REFRESH -> ChoiceDialog(
            "Aktualisierungsintervall", listOf(30, 60, 120, 180, 0), s.refreshMinutes,
            label = { if (it == 0) "Nur manuell" else if (it < 60) "$it Minuten" else "${it / 60} Stunde(n)" },
            onSelect = { v -> vm.updateSettings { it.setRefreshMinutes(v) } }, onDismiss = { dlg = Dlg.NONE },
            description = { if (it == 30) "Höherer Datenverbrauch" else null },
        )
        Dlg.TEMP -> ChoiceDialog("Temperatur", TempUnit.entries.toList(), s.tempUnit, { it.label }, { v -> vm.updateSettings { it.setTempUnit(v) } }, { dlg = Dlg.NONE })
        Dlg.WIND -> ChoiceDialog("Windgeschwindigkeit", WindUnit.entries.toList(), s.windUnit, { it.label }, { v -> vm.updateSettings { it.setWindUnit(v) } }, { dlg = Dlg.NONE })
        Dlg.PRECIP -> ChoiceDialog("Niederschlag", PrecipUnit.entries.toList(), s.precipUnit, { it.label }, { v -> vm.updateSettings { it.setPrecipUnit(v) } }, { dlg = Dlg.NONE })
        Dlg.SNOW -> ChoiceDialog("Schneehöhe", SnowUnit.entries.toList(), s.snowUnit, { it.label }, { v -> vm.updateSettings { it.setSnowUnit(v) } }, { dlg = Dlg.NONE })
        Dlg.MAP -> ChoiceDialog("Kartenstil", MapStyle.entries.toList(), s.mapStyle, { it.label }, { v -> vm.updateSettings { it.setMapStyle(v) } }, { dlg = Dlg.NONE })
        Dlg.SNOWMODE -> ChoiceDialog(
            "Kachel „Schneehöhe & Wintersport“", TileMode.entries.toList(), s.snowMode, { it.label },
            { v -> vm.updateSettings { it.setSnowMode(v) } }, { dlg = Dlg.NONE },
            description = {
                when (it) {
                    TileMode.AUTO -> "November bis April oder wenn Schnee liegt/angesagt ist (empfohlen)"
                    TileMode.ALWAYS -> "Ganzjährig anzeigen"
                    TileMode.OFF -> "Nie anzeigen; Reiter „Schnee“ wird durch „Vorhersage“ ersetzt"
                }
            },
        )
        Dlg.SUNMODE -> ChoiceDialog(
            "Kachel „Sonne & UV“", TileMode.entries.toList(), s.sunMode, { it.label },
            { v -> vm.updateSettings { it.setSunMode(v) } }, { dlg = Dlg.NONE },
            description = {
                when (it) {
                    TileMode.AUTO -> "Erscheint, wenn die Schnee-Kachel nicht angezeigt wird (Sommer)"
                    TileMode.ALWAYS -> "Ganzjährig anzeigen"
                    TileMode.OFF -> "Nie anzeigen"
                }
            },
        )
        Dlg.NONE -> Unit
    }
}

@Composable
private fun ProviderDialog(title: String, options: List<ProviderId>, selected: ProviderId, feature: Feature, onSelect: (ProviderId) -> Unit, onDismiss: () -> Unit) {
    ChoiceDialog(
        title = title, options = options, selected = selected, label = { it.displayName },
        description = { ProviderOptions.description(it, feature) }, onSelect = onSelect, onDismiss = onDismiss,
    )
}
