package cl.clpconversor.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

// Rutas con tipo (Navigation Compose 2.8+).
@Serializable data object ConverterRoute
@Serializable data object IndicatorsRoute
@Serializable data object ToolsRoute

/** Ajustes: pantalla completa sin barra inferior, se abre desde Indicadores o Herramientas. */
@Serializable data object SettingsRoute

/** Las 3 pestañas de la barra inferior: ícono relleno si está activa, delineado si no. */
enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    CONVERTER(ConverterRoute, "Conversor", Icons.Filled.CurrencyExchange, Icons.Outlined.CurrencyExchange),
    INDICATORS(IndicatorsRoute, "Indicadores", Icons.AutoMirrored.Filled.ShowChart, Icons.AutoMirrored.Outlined.ShowChart),
    TOOLS(ToolsRoute, "Herramientas", Icons.Filled.Calculate, Icons.Outlined.Calculate),
}
