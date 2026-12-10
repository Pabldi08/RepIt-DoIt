package com.pad.repitdoit.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DefaultNavigationRailOverride
import androidx.compose.material3.ExperimentalMaterial3ComponentOverrideApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalNavigationRailOverride
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailOverride
import androidx.compose.material3.NavigationRailOverrideScope
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_MEDIUM_LOWER_BOUND
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScope
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.pad.repitdoit.core.ui.common.NfcInfoPanel
import com.pad.repitdoit.core.ui.common.OnBackHandler
import com.pad.repitdoit.core.ui.common.platformTopPadding
import com.pad.repitdoit.core.utility.loadImage
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

// Organiza el contenido principal, la barra de navegación y las opciones para añadir ejercicios.
@OptIn(ExperimentalMaterial3ComponentOverrideApi::class)
@Composable
fun MainScaffold(
    currentDestination: NavDestination?,
    onNavigate: (Route) -> Unit,
    showScanOptions: Boolean,
    onQrClick: () -> Unit,
    nfcPanelVisible: Boolean,
    onNfcPanelVisibilityChange: (Boolean) -> Unit,
    showingWorkoutSession: Boolean,
    content: @Composable () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var addMenuExpanded by remember { mutableStateOf(false) }
    var addButtonCenter by remember { mutableStateOf<Offset?>(null) }
    var scaffoldOrigin by remember { mutableStateOf(Offset.Zero) }
    // Adapta la navegación al tamaño, la orientación y la postura de la ventana.
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val windowSize = LocalWindowInfo.current.containerSize
    val isLandscape = windowSize.width > windowSize.height
    val isTabletop = adaptiveInfo.windowPosture.isTabletop
    val isSessionFlex = isTabletop && isLandscape
    /*
    val navigationInfo = if (isTabletop && !isLandscape) {
        WindowAdaptiveInfo(adaptiveInfo.windowSizeClass, Posture())
    } else {
        adaptiveInfo
    }
    val useSessionRail = showingWorkoutSession && !isSessionFlex && isWide
    val navigationLayout = if (useSessionRail) {
        NavigationSuiteType.NavigationRail
    } else {
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(navigationInfo)
    }
    */
    val isWide = adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM_LOWER_BOUND)
    val navigationLayout = if (
        (isLandscape || isWide) && !isSessionFlex
    ) {
        NavigationSuiteType.NavigationRail
    } else {
        NavigationSuiteType.NavigationBar
    }

    val isNavigationBar = navigationLayout == NavigationSuiteType.NavigationBar
    // La sesión gestiona sus propias zonas seguras según la postura de la ventana.
    val contentInsets = if (showingWorkoutSession) Modifier else Modifier.statusBarsPadding()

    Box(
        Modifier.fillMaxSize().onGloballyPositioned {
            scaffoldOrigin = it.positionInRoot()
        }
    ) {
        CompositionLocalProvider(
            LocalNavigationRailOverride provides CenteredNavigationRailOverride
        ) {
            NavigationSuiteScaffold(
                modifier = Modifier.fillMaxSize(),
                layoutType = navigationLayout,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                navigationSuiteItems = {
                    AppNavigationItems(
                        showScanOptions = showScanOptions,
                        currentDestination = currentDestination,
                        onNavigate = { route ->
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            addMenuExpanded = false
                            onNavigate(route)
                        },
                        addMenuExpanded = addMenuExpanded,
                        onAddClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            addMenuExpanded = !addMenuExpanded
                        },
                        onAddButtonPositioned = { addButtonCenter = it }
                    )
                }
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .then(contentInsets)
                        .padding(top = platformTopPadding)
                ) {
                    content()
                }
            }
        }

        OnBackHandler(enabled = addMenuExpanded || nfcPanelVisible) {
            if (nfcPanelVisible) {
                onNfcPanelVisibilityChange(false)
            } else {
                addMenuExpanded = false
            }
        }

        addButtonCenter?.let { center ->
            AddExerciseMenu(
                showScanOptions = showScanOptions,
                expanded = addMenuExpanded,
                anchorCenter = center - scaffoldOrigin,
                isNavigationBar = isNavigationBar,
                onNfcClick = {
                    addMenuExpanded = false
                    onNfcPanelVisibilityChange(true)
                },
                onQrClick = {
                    addMenuExpanded = false
                    onQrClick()
                },
                onManualClick = {
                    addMenuExpanded = false
                    onNavigate(Route.Catalogue())
                }
            )
        }
        NfcInfoPanel(
            visible = showScanOptions && nfcPanelVisible,
            onDismiss = { onNfcPanelVisibilityChange(false) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ComponentOverrideApi::class)
private object CenteredNavigationRailOverride : NavigationRailOverride {
    @Composable
    override fun NavigationRailOverrideScope.NavigationRail() {
        CompositionLocalProvider(LocalNavigationRailOverride provides DefaultNavigationRailOverride) {
            NavigationRail(
                modifier = modifier,
                containerColor = containerColor,
                contentColor = contentColor,
                header = header,
                windowInsets = windowInsets
            ) {
                Spacer(Modifier.weight(1f))

                Column(
                    verticalArrangement = Arrangement.spacedBy(30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    content()
                }

                Spacer(Modifier.weight(1f))
            }
        }
    }
}

fun NavigationSuiteScope.AppNavigationItems(
    currentDestination: NavDestination?,
    onNavigate: (Route) -> Unit,
    addMenuExpanded: Boolean,
    showScanOptions: Boolean,
    onAddClick: () -> Unit,
    onAddButtonPositioned: (Offset) -> Unit
) {
    item (
        selected = currentDestination?.hasRoute<Route.Home>() == true,
        onClick = { onNavigate(Route.Home) },
        icon = {
            Icon (
                painter = painterResource(loadImage("iconHouse")),
                contentDescription = "Home",
                modifier = Modifier.size(24.dp)
            )
        },
        label = { Text ("Home") }
    )
    item (
        selected = currentDestination?.hasRoute<Route.Training>() == true,
        onClick = { onNavigate(Route.Training) },
        icon = {
            Icon (
                painter = painterResource(loadImage("iconDumbbell")),
                contentDescription = "Entrenar",
                modifier = Modifier.size(24.dp)
            )
        },
        label = { Text ("Entrenar") }
    )
    if (showScanOptions) {
        item(
            selected = false,
            onClick = onAddClick,
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .onGloballyPositioned {
                            onAddButtonPositioned(it.boundsInRoot().center)
                        }
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                        .semantics {
                            contentDescription =
                                if (addMenuExpanded) "Close Menu"
                                else "Add exercise"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon (
                        painter = painterResource(loadImage("iconSearch")),
                        contentDescription = "Training",
                        modifier = Modifier.size(24.dp),
                        tint = Color.Unspecified
                    )
                }
            }
        )
    }
    item (
        selected = currentDestination?.hasRoute<Route.Gamification>() == true,
        onClick = { onNavigate(Route.Gamification) },
        icon = {
            Icon (
                painter = painterResource(loadImage("iconAchievement")),
                contentDescription = "Progreso",
                modifier = Modifier.size(24.dp)
            )
        },
        label = { Text ("Progreso") }
    )
    item (
        selected = currentDestination?.hasRoute<Route.Profile>() == true,
        onClick = { onNavigate(Route.Profile) },
        icon = {
            Icon (
                painter = painterResource(loadImage("iconProfile")),
                contentDescription = "Perfil",
                modifier = Modifier.size(24.dp)
            )
        },
        label = { Text ("Perfil") }
    )
}


@Composable
private fun AddExerciseMenu(
    expanded: Boolean,
    showScanOptions: Boolean,
    anchorCenter: Offset,
    isNavigationBar: Boolean,
    onNfcClick: () -> Unit,
    onQrClick: () -> Unit,
    onManualClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    var menuSize by remember { mutableStateOf(IntSize.Zero) }
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(
            durationMillis = 250,
            easing = FastOutSlowInEasing
        ),
        label = "Add menu expansion"
    )
    if (progress > 0f) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = AbsoluteAlignment.TopLeft
        ) {
            Row(
                modifier = Modifier
                    .onSizeChanged { menuSize = it }

                    .absoluteOffset { //Funciones que hacen lo relacionado con la posición de las burbujas
                        val clearance = 38.dp.toPx()
                        val x = when {
                            isNavigationBar -> anchorCenter.x - menuSize.width / 2f
                            isLtr -> anchorCenter.x + clearance
                            else -> anchorCenter.x - clearance - menuSize.width
                        }
                        val y = if (isNavigationBar) {
                            anchorCenter.y - clearance - menuSize.height
                        } else {
                            anchorCenter.y - menuSize.height / 2f
                        }
                        IntOffset(x.roundToInt(), y.roundToInt())
                    }
                    .graphicsLayer {
                        alpha = progress
                        scaleX = progress
                        scaleY = progress
                        transformOrigin = when {
                            isNavigationBar -> TransformOrigin(0.5f, 1f)
                            isLtr -> TransformOrigin(0f, 0.5f)
                            else -> TransformOrigin(1f, 0.5f)
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (showScanOptions) {
                    AddMenuAction(
                        text = "NFC",
                        icon = loadImage("addNFC"),
                        enabled = expanded,
                        onClick = onNfcClick
                    )
                    AddMenuAction(
                        text = "QR",
                        icon = loadImage("addQR"),
                        enabled = expanded,
                        onClick = onQrClick
                    )
                    AddMenuAction(
                        text = "Manual",
                        icon = loadImage("addManual"),
                        enabled = expanded,
                        onClick = onManualClick
                    )
                }
            }
        }
    }
}

@Composable
private fun AddMenuAction(
    text: String,
    icon: DrawableResource,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center
    ) {
        SmallFloatingActionButton(
            onClick = {
                if (enabled) onClick()
            },
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = text,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
