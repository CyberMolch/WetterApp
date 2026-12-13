package de.wetterapp.mobile.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleOut
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.wetterapp.mobile.AppContainer
import de.wetterapp.mobile.ui.details.AirQualityScreen
import de.wetterapp.mobile.ui.details.AstroScreen
import de.wetterapp.mobile.ui.details.WarningsScreen
import de.wetterapp.mobile.ui.forecast.DayDetailScreen
import de.wetterapp.mobile.ui.forecast.ForecastScreen
import de.wetterapp.mobile.ui.home.HomeScreen
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.locations.LocationsScreen
import de.wetterapp.mobile.ui.more.InfoPage
import de.wetterapp.mobile.ui.more.InfoScreen
import de.wetterapp.mobile.ui.more.MoreScreen
import de.wetterapp.mobile.ui.more.SettingsScreen
import de.wetterapp.mobile.ui.pollen.PollenScreen
import de.wetterapp.mobile.ui.radar.RadarScreen
import de.wetterapp.mobile.ui.snow.SnowScreen
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WDims
import de.wetterapp.mobile.ui.theme.WType

object Routes {
    const val HOME = "home"
    const val RADAR = "radar"
    const val SNOW = "snow"
    const val POLLEN = "pollen"
    const val MORE = "more"
    const val FORECAST = "forecast"
    const val DAY = "day/{date}"
    const val AIR = "air"
    const val ASTRO = "astro"
    const val WARNINGS = "warnings"
    const val LOCATIONS = "locations?search={search}"
    const val SETTINGS = "settings"
    const val INFO = "info/{page}"

    fun day(date: String) = "day/$date"
    fun locations(search: Boolean = false) = "locations?search=$search"
    fun info(page: InfoPage) = "info/${page.name}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

/** Reiter der Navigationsleiste (Design 1.0b). Schnee & Wintersport: Startseiten-Kachel (saisonal) und „Mehr“. */
private val appTabs = listOf(
    Tab(Routes.HOME, "Wetter", AppIcons.Sun),
    Tab(Routes.RADAR, "Radar", AppIcons.Radar),
    Tab(Routes.WARNINGS, "Warnungen", AppIcons.Warning),
    Tab(Routes.POLLEN, "Pollen", AppIcons.PollenDots),
    Tab(Routes.MORE, "Mehr", AppIcons.Person),
)

@Composable
fun AppRoot(container: AppContainer, pendingRoute: String?, onRouteConsumed: () -> Unit) {
    val vm: MainViewModel = viewModel(factory = viewModelFactory { initializer { MainViewModel(container) } })
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dashboard by vm.dashboard.collectAsStateWithLifecycle()
    val tabs = appTabs
    val alertLevel = dashboard.alerts.data?.alerts?.maxOfOrNull { it.severity.level }

    // Standortberechtigung (genau oder ungefähr – beides wird akzeptiert).
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) vm.locate(select = true)
        vm.onboardingDone()
    }
    val requestLocation: () -> Unit = {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) {
            when (pendingRoute) {
                "warnings" -> nav.navigateTab(Routes.WARNINGS)
                "pollen" -> nav.navigateTab(Routes.POLLEN)
            }
            onRouteConsumed()
        }
    }

    // Animationen nur, wenn in der App aktiviert und nicht systemweit abgeschaltet.
    val context = androidx.compose.ui.platform.LocalContext.current
    val systemAnimations = remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val animations = settings.animations && systemAnimations
    // Höhe von Statusleiste/Kamera-Aussparung: Dieser Bereich wird nach dem Inhalt mit dem
    // App-Hintergrund übermalt, damit beim Scrollen nichts unter der Statusleiste durchläuft.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val statusTop = WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(density).toFloat()
    val fadePx = with(density) { 10.dp.toPx() }
    androidx.compose.runtime.CompositionLocalProvider(de.wetterapp.mobile.ui.theme.LocalAnimationsEnabled provides animations) {
    Box(
        Modifier.fillMaxSize().background(WColors.background).drawWithContent {
            drawContent()
            if (statusTop > 0f && currentRoute != Routes.RADAR) {
                // Gleicher Verlauf wie der Bildschirmhintergrund (über die volle Größe berechnet), nur oben sichtbar
                clipRect(bottom = statusTop) { drawRect(WColors.background) }
                // Dezente Schattenkante unter der Statusleiste (passt zu jedem Verlaufston)
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0x33050B16), Color(0x00050B16)),
                        startY = statusTop, endY = statusTop + fadePx,
                    ),
                    topLeft = Offset(0f, statusTop),
                    size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                )
            }
        },
    ) {
        NavHost(
            nav, startDestination = Routes.HOME, modifier = Modifier.fillMaxSize(),
            enterTransition = {
                if (animations) fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.97f) else fadeIn(tween(0))
            },
            exitTransition = { if (animations) fadeOut(tween(200)) else fadeOut(tween(0)) },
            popEnterTransition = { if (animations) fadeIn(tween(260)) else fadeIn(tween(0)) },
            popExitTransition = {
                if (animations) fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.97f) else fadeOut(tween(0))
            },
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    vm = vm,
                    onOpenLocations = { nav.navigate(Routes.locations()) },
                    onSearch = { nav.navigate(Routes.locations(search = true)) },
                    onWarnings = { nav.navigateTab(Routes.WARNINGS) },
                    onForecast = { if (tabs.any { it.route == Routes.FORECAST }) nav.navigateTab(Routes.FORECAST) else nav.navigate(Routes.FORECAST) },
                    onDay = { nav.navigate(Routes.day(it)) },
                    onRadar = { nav.navigateTab(Routes.RADAR) },
                    onSnow = { nav.navigate(Routes.SNOW) },
                    onPollen = { nav.navigateTab(Routes.POLLEN) },
                    onAir = { nav.navigate(Routes.AIR) },
                    onAstro = { nav.navigate(Routes.ASTRO) },
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onRequestLocation = requestLocation,
                )
            }
            composable(Routes.RADAR) {
                RadarScreen(vm = vm, fullscreen = fullscreen, onToggleFullscreen = { fullscreen = !fullscreen })
            }
            composable(Routes.SNOW) { SnowScreen(vm = vm, onBack = { nav.popBackStack() }) }
            composable(Routes.POLLEN) { PollenScreen(vm = vm) }
            composable(Routes.MORE) {
                MoreScreen(
                    vm = vm,
                    onNavigate = { nav.navigate(it) },
                )
            }
            composable(Routes.FORECAST) {
                val isTab = tabs.any { it.route == Routes.FORECAST }
                ForecastScreen(vm = vm, onBack = if (isTab) null else ({ nav.popBackStack() }), onDay = { nav.navigate(Routes.day(it)) })
            }
            composable(Routes.DAY, arguments = listOf(navArgument("date") { type = NavType.StringType })) { entry ->
                DayDetailScreen(vm = vm, date = entry.arguments?.getString("date").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable(Routes.AIR) { AirQualityScreen(vm = vm, onBack = { nav.popBackStack() }) }
            composable(Routes.ASTRO) { AstroScreen(vm = vm, onBack = { nav.popBackStack() }) }
            composable(Routes.WARNINGS) {
                WarningsScreen(vm = vm, onBack = null, onSettings = { nav.navigate(Routes.SETTINGS) })
            }
            composable(
                Routes.LOCATIONS,
                arguments = listOf(navArgument("search") { type = NavType.BoolType; defaultValue = false }),
            ) { entry ->
                LocationsScreen(
                    vm = vm,
                    focusSearch = entry.arguments?.getBoolean("search") ?: false,
                    onBack = { nav.popBackStack() },
                    onRequestLocation = requestLocation,
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(vm = vm, onBack = { nav.popBackStack() }, onNavigate = { nav.navigate(it) })
            }
            composable(Routes.INFO, arguments = listOf(navArgument("page") { type = NavType.StringType })) { entry ->
                val page = InfoPage.entries.firstOrNull { it.name == entry.arguments?.getString("page") } ?: InfoPage.ABOUT
                InfoScreen(vm = vm, page = page, onBack = { nav.popBackStack() })
            }
        }

        val showBar = currentRoute in tabs.map { it.route } && !(fullscreen && currentRoute == Routes.RADAR)
        AnimatedVisibility(
            showBar,
            enter = slideInVertically(tween(280)) { it } + fadeIn(),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            // Deckender Unterbau: Inhalt läuft beim Scrollen nicht mehr neben, unter oder durch die Leiste
            // (auch nicht im Gestenbereich). Auf dem Radar bleibt die Karte bis zum Rand sichtbar.
            val backdrop = currentRoute != Routes.RADAR
            Column(Modifier.fillMaxWidth()) {
                if (backdrop) {
                    Box(
                        Modifier.fillMaxWidth().height(14.dp).background(
                            Brush.verticalGradient(listOf(WColors.BgBottom.copy(alpha = 0f), WColors.BgBottom)),
                        ),
                    )
                }
                Box(Modifier.fillMaxWidth().then(if (backdrop) Modifier.background(WColors.BgBottom) else Modifier)) {
                    BottomBar(tabs, currentRoute, alertLevel) { nav.navigateTab(it) }
                }
            }
        }

        // Erster Start: transparente Abfrage zur Standortnutzung.
        if (!settings.onboardingDone && currentRoute == Routes.HOME) {
            OnboardingDialog(
                onAllow = requestLocation,
                onManual = {
                    vm.onboardingDone()
                    vm.updateSettings { it.setUseDeviceLocation(false) }
                    nav.navigate(Routes.locations(search = true))
                },
            )
        }
    }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Untere Navigationsleiste (Design 1.0b): flach, volle Breite, aktiver Reiter mit Leuchtlinie oben. */
@Composable
private fun BottomBar(tabs: List<Tab>, currentRoute: String?, alertLevel: Int?, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF14202F), Color(0xFF0C1522))))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(WColors.NavBorder.copy(alpha = 0.8f)))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(WDims.NavHeight)) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val sel by animateFloatAsState(if (selected) 1f else 0f, tween(260), label = "tab")
                val tint by animateColorAsState(if (selected) WColors.TextPrimary else WColors.NavUnselected, tween(260), label = "tint")
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .drawBehind {
                            if (sel > 0f) {
                                val lineW = size.width * 0.62f * sel
                                drawLine(
                                    WColors.NavIndicator, Offset((size.width - lineW) / 2, 1.5.dp.toPx()), Offset((size.width + lineW) / 2, 1.5.dp.toPx()),
                                    3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                )
                                drawRect(
                                    Brush.verticalGradient(listOf(WColors.NavIndicator.copy(alpha = 0.16f * sel), Color.Transparent), endY = size.height * 0.8f),
                                )
                            }
                        }
                        .semantics {
                            this.selected = selected
                            contentDescription = tab.label
                        }
                        .clickable(role = Role.Tab) { onSelect(tab.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box {
                        if (tab.route == Routes.HOME && selected) {
                            de.wetterapp.mobile.ui.components.WeatherGlyph(
                                de.wetterapp.mobile.domain.WeatherCondition.PARTLY_CLOUDY, true, 26.dp,
                                Modifier.graphicsLayer { scaleX = 0.85f + 0.15f * sel; scaleY = 0.85f + 0.15f * sel },
                            )
                        } else {
                            Icon(
                                tab.icon, null, tint = if (tab.route == Routes.WARNINGS && alertLevel != null && !selected) (WColors.WarningColors[alertLevel] ?: tint) else tint,
                                modifier = Modifier.size(25.dp).graphicsLayer { scaleX = 1f + 0.08f * sel; scaleY = 1f + 0.08f * sel },
                            )
                        }
                        if (tab.route == Routes.WARNINGS && alertLevel != null) {
                            Box(
                                Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-1).dp).size(8.dp).clip(CircleShape)
                                    .background(WColors.WarningColors[alertLevel] ?: WColors.HighRed),
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(tab.label, style = WType.NavLabel.copy(color = tint, fontSize = 11.sp), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun OnboardingDialog(onAllow: () -> Unit, onManual: () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    if (!visible) return
    Dialog(onDismissRequest = {}) {
        Column(
            Modifier.clip(RoundedCornerShape(22.dp)).background(WColors.CardTop).border(1.dp, WColors.CardBorder, RoundedCornerShape(22.dp)).padding(20.dp),
        ) {
            Icon(AppIcons.Pin, null, tint = WColors.Pin, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(10.dp))
            Text("Wetter für deinen Standort?", style = WType.Title)
            Spacer(Modifier.height(8.dp))
            Text(
                "Die WetterApp kann deinen Standort verwenden, um das Wetter vor Ort anzuzeigen. " +
                    "Die Koordinaten werden nur gerundet an die gewählten Wetterdienste übertragen und nicht gespeichert oder weitergegeben. " +
                    "Ein ungefährer Standort genügt. Ohne Freigabe kannst du jeden Ort manuell suchen.",
                style = WType.Body.copy(color = WColors.TextSecondary),
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { visible = false; onAllow() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = WColors.Accent),
            ) { Text("Standort freigeben") }
            TextButton(onClick = { visible = false; onManual() }, modifier = Modifier.fillMaxWidth()) {
                Text("Ort manuell suchen", color = WColors.AccentLight)
            }
        }
    }
}
