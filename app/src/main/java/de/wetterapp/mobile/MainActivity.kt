package de.wetterapp.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import de.wetterapp.mobile.notify.Notifier
import de.wetterapp.mobile.ui.AppRoot
import de.wetterapp.mobile.ui.theme.WetterTheme

class MainActivity : ComponentActivity() {
    /** Ziel aus einer Benachrichtigung (z. B. "warnings"). */
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        pendingRoute.value = intent?.getStringExtra(Notifier.EXTRA_ROUTE)
        if (BuildConfig.DEBUG) de.wetterapp.mobile.ui.components.SceneDemo.apply(intent)
        val container = (application as WetterApp).container
        setContent {
            WetterTheme {
                AppRoot(
                    container = container,
                    pendingRoute = pendingRoute.value,
                    onRouteConsumed = { pendingRoute.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifier.EXTRA_ROUTE)?.let { pendingRoute.value = it }
        if (BuildConfig.DEBUG) de.wetterapp.mobile.ui.components.SceneDemo.apply(intent)
    }
}
