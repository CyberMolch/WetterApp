package de.wetterapp.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.wetterapp.mobile.AppContainer
import de.wetterapp.mobile.ui.theme.WColors

// Vorläufiger Platzhalter für den ersten CI-Lauf.
@Composable
fun AppRoot(container: AppContainer, pendingRoute: String?, onRouteConsumed: () -> Unit) {
    Box(Modifier.fillMaxSize().background(WColors.background), contentAlignment = Alignment.Center) {
        Text("WetterApp")
    }
}
