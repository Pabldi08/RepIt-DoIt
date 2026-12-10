package com.pad.repitdoit


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_EXPANDED_LOWER_BOUND
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_MEDIUM_LOWER_BOUND
import com.pad.repitdoit.di.AppContainer
import com.pad.repitdoit.core.platform.supportsScanOptions
import com.pad.repitdoit.core.ui.theme.AppTheme
import com.pad.repitdoit.navigation.AppNavigation
import com.pad.repitdoit.navigation.MainScaffold
import com.pad.repitdoit.navigation.Route
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.pad.repitdoit.features.session.presentation.screen.AuthRoot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

enum class AppWindowSize {
    Compact,
    Medium,
    Extended
}

private enum class SessionStartup { Checking, Ready, ReadFailed }

// Monta el tema y el contenido principal según el tamaño de la ventana.
@Composable
fun App(
    appContainer: AppContainer,
    qrCameraScreen: @Composable ((String) -> Unit) -> Unit = { _ -> },
    nfcEquipmentIds: Flow<String> = emptyFlow(),
    toScreen: Route? = null
) {

    AppTheme {
        var startup by remember(appContainer) { mutableStateOf(SessionStartup.Checking) }
        var attempt by remember(appContainer) { mutableIntStateOf(0) }

        LaunchedEffect(appContainer, attempt) {
            startup = try {
                appContainer.restoreSessionUseCase()
                SessionStartup.Ready
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                SessionStartup.ReadFailed
            }
        }

        when (startup) {
            SessionStartup.Checking -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            SessionStartup.ReadFailed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("No se ha podido comprobar la sesión.", textAlign = TextAlign.Center)
                    TextButton(onClick = {
                        startup = SessionStartup.Checking
                        attempt++
                    }) {
                        Text("Reintentar")
                    }
                }
            }
            SessionStartup.Ready -> {
                val session by appContainer.getCurrentSessionUseCase().collectAsStateWithLifecycle()

                key(session?.id, session?.userId) {
                    val screenOwner = remember(appContainer) {
                        object : ViewModelStoreOwner {
                            override val viewModelStore = ViewModelStore()
                        }
                    }

                    DisposableEffect(screenOwner) {
                        onDispose { screenOwner.viewModelStore.clear() }
                    }

                    CompositionLocalProvider(LocalViewModelStoreOwner provides screenOwner) {
                        if (session == null) {
                            AuthRoot(appContainer)
                        } else {
                            AppContent(appContainer, qrCameraScreen, nfcEquipmentIds, toScreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppContent(
    appContainer: AppContainer,
    qrCameraScreen: @Composable ((String) -> Unit) -> Unit,
    nfcEquipmentIds: Flow<String>,
    toScreen: Route?
) {
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val windowSize = getWindowSize(windowSizeClass)
    val navController = rememberNavController()

    val backStackEntry by navController.currentBackStackEntryAsState()
    var nfcPanelVisible by remember { mutableStateOf(false) }
    var activeWorkoutId by rememberSaveable { mutableStateOf<String?>(null) }

    MainScaffold(
        showScanOptions = supportsScanOptions(),
        currentDestination = backStackEntry?.destination,
        onNavigate = { route ->
            if (route != Route.Training || navController.currentDestination?.hasRoute<Route.Training>() != true) {
                navController.navigate(route) { launchSingleTop = true }
            }
        },
        nfcPanelVisible = nfcPanelVisible,
        onNfcPanelVisibilityChange = { nfcPanelVisible = it },
        onQrClick = {
            navController.navigate(Route.QrCamera) {
                launchSingleTop = true
            }
        },
        showingWorkoutSession = true
    ) {
        AppNavigation(
            navController = navController,
            windowSize = windowSize,
            appContainer = appContainer,
            qrCameraScreen = qrCameraScreen,
            activeWorkoutId = activeWorkoutId,
            onStartWorkout = { workoutId ->
                if (activeWorkoutId == null) activeWorkoutId = workoutId
                if (navController.currentDestination?.hasRoute<Route.Training>() != true) {
                    navController.navigate(Route.Training) { launchSingleTop = true }
                }
            },
            onCloseWorkout = { activeWorkoutId = null }
        )
    }
    // Abre el destino solicitado desde fuera de la navegación principal.
    LaunchedEffect(toScreen) {
        val route = toScreen ?: return@LaunchedEffect
        navController.navigate(route) {
            launchSingleTop = true
        }
    }
    // Escucha las lecturas NFC para abrir el catálogo del equipo escaneado.
    LaunchedEffect(nfcEquipmentIds, navController) {
        nfcEquipmentIds.collect { equipmentId ->
            nfcPanelVisible = false

            val currentEntry = navController.currentBackStackEntry
            val currentMachineId = currentEntry
                ?.takeIf { it.destination.hasRoute<Route.Catalogue>() }
                ?.toRoute<Route.Catalogue>()
                ?.machineId

            if (currentMachineId == equipmentId) return@collect

            navController.navigate(Route.Catalogue(machineId = equipmentId)) {
                when {
                    currentMachineId != null ->
                        popUpTo<Route.Catalogue> { inclusive = true }
                    currentEntry?.destination?.hasRoute<Route.QrCamera>() == true ->
                        popUpTo<Route.QrCamera> { inclusive = true }
                }
            }
        }
    }
}

fun getWindowSize(
    windowSizeClass: WindowSizeClass
): AppWindowSize {
    return when {
        windowSizeClass.isWidthAtLeastBreakpoint(
            WIDTH_DP_EXPANDED_LOWER_BOUND
        ) -> AppWindowSize.Extended
        windowSizeClass.isWidthAtLeastBreakpoint(
            WIDTH_DP_MEDIUM_LOWER_BOUND
        ) -> AppWindowSize.Medium
        else -> AppWindowSize.Compact
    }
}




