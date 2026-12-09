package cl.clpconversor.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import cl.clpconversor.ui.common.LaunchRequest
import cl.clpconversor.ui.common.QuotesViewModel
import cl.clpconversor.ui.converter.ConverterScreen
import cl.clpconversor.ui.indicators.IndicatorsScreen
import cl.clpconversor.ui.settings.SettingsScreen
import cl.clpconversor.ui.theme.ClpTheme
import cl.clpconversor.ui.tools.ToolsScreen

@Composable
fun ClpConversorNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val c = ClpTheme.colors

    // Estado compartido por las pestañas (con alcance de la Activity, el mismo que usa MainActivity).
    val quotesViewModel: QuotesViewModel = hiltViewModel()
    val quotesState by quotesViewModel.uiState.collectAsStateWithLifecycle()
    val pendingLaunch by quotesViewModel.pendingLaunch.collectAsStateWithLifecycle()

    // Al abrir la app o volver a ella: actualiza si los datos tienen más de 15 minutos.
    LifecycleResumeEffect(Unit) {
        quotesViewModel.refreshIfStale()
        onPauseOrDispose { }
    }

    val onSettings = currentDestination?.hasRoute(SettingsRoute::class) == true
    val openSettings: () -> Unit = { navController.navigate(SettingsRoute) { launchSingleTop = true } }

    Scaffold(
        containerColor = c.background,
        contentColor = c.textPrimary,
        bottomBar = {
            if (!onSettings) {
                Column {
                    HorizontalDivider(color = c.border)
                    NavigationBar(containerColor = c.navBar, tonalElevation = 0.dp) {
                        TopLevelDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(dest.route::class)
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navController.navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = null,
                                    )
                                },
                                label = {
                                    Text(
                                        dest.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = c.accent,
                                    selectedTextColor = c.textPrimary,
                                    indicatorColor = c.accent.copy(alpha = 0.18f),
                                    unselectedIconColor = c.textSecondary,
                                    unselectedTextColor = c.textSecondary,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ConverterRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<ConverterRoute> {
                ConverterScreen(
                    quotesState = quotesState,
                    onRefresh = quotesViewModel::refresh,
                    pendingSource = (pendingLaunch as? LaunchRequest.Convert)?.from,
                    onPendingConsumed = quotesViewModel::consumeLaunch,
                    onOpenSettings = openSettings,
                )
            }
            composable<IndicatorsRoute> {
                IndicatorsScreen(
                    quotesState = quotesState,
                    onRefresh = quotesViewModel::refresh,
                    // "Convertir" desde el detalle: el efecto de abajo lleva al conversor con ese origen.
                    onConvert = quotesViewModel::requestConversionFrom,
                    onOpenSettings = openSettings,
                )
            }
            composable<ToolsRoute> {
                ToolsScreen(
                    pendingTool = (pendingLaunch as? LaunchRequest.OpenTool)?.tool,
                    onPendingToolConsumed = quotesViewModel::consumeLaunch,
                    onOpenSettings = openSettings,
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    quotesState = quotesState,
                    onRefresh = quotesViewModel::refresh,
                    onBack = {
                        // Evita sacar la pestaña de inicio si se toca "Volver" dos veces seguidas.
                        if (navController.currentDestination?.hasRoute(SettingsRoute::class) == true) {
                            navController.popBackStack()
                        }
                    },
                )
            }
        }

        // Pedidos desde fuera (widget, accesos directos, alertas, cortina) o desde otra pestaña.
        // Va después de NavHost para que el grafo ya exista. El conversor y las herramientas
        // marcan el pedido como atendido cuando aplican el origen o la herramienta.
        LaunchedEffect(pendingLaunch) {
            val request = pendingLaunch ?: return@LaunchedEffect
            if (navController.currentDestination?.hasRoute(SettingsRoute::class) == true) {
                navController.popBackStack()
            }
            when (request) {
                is LaunchRequest.Convert -> navController.navigateToTab(ConverterRoute)
                is LaunchRequest.OpenTool -> navController.navigateToTab(ToolsRoute)
                LaunchRequest.OpenIndicators -> {
                    navController.navigateToTab(IndicatorsRoute)
                    quotesViewModel.consumeLaunch()
                }
            }
        }
    }
}

/** Patrón estándar de pestañas: no apilar destinos y recordar el estado de cada una. */
private fun NavHostController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
