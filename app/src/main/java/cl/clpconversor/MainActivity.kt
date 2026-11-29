package cl.clpconversor

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.clpconversor.ui.common.LaunchIntents
import cl.clpconversor.ui.common.QuotesViewModel
import cl.clpconversor.ui.common.SettingsViewModel
import cl.clpconversor.ui.navigation.ClpConversorNavHost
import cl.clpconversor.ui.theme.ClpConversorTheme
import cl.clpconversor.ui.theme.isDarkTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val settingsViewModel: SettingsViewModel by viewModels()

    // Misma instancia que obtiene ClpConversorNavHost con hiltViewModel() (ambos usan la Activity).
    private val quotesViewModel: QuotesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // debe ir antes de super.onCreate
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Abierta desde el widget, un acceso directo, una alerta o la cortina.
        // Al rotar la pantalla (savedInstanceState != null) el pedido ya se atendió.
        if (savedInstanceState == null) handleLaunchIntent(intent)

        setContent {
            val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
            val dark = isDarkTheme(themeMode)

            // Íconos de la barra de estado claros u oscuros según el tema elegido en la app.
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            ClpConversorTheme(themeMode = themeMode) {
                ClpConversorNavHost()
            }
        }
    }

    // launchMode="singleTask": si la app ya estaba abierta, el nuevo pedido llega por aquí.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        // Desde "Recientes" Android repite el intent original: no se vuelve a aplicar.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        LaunchIntents.parse(intent)?.let(quotesViewModel::handleLaunch)
    }
}
