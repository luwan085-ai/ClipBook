package com.clipbook.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.room.Room
import com.clipbook.app.billing.PlayBillingRepository
import com.clipbook.app.ui.home.HomeRoute
import com.clipbook.app.ui.navigation.ClipBookDestination
import com.clipbook.app.ui.navigation.ClipBookRoutes
import com.clipbook.app.ui.navigation.SettingsRoute
import com.clipbook.app.ui.theme.ClipBookTheme
import com.clipbook.core.data.database.ClipBookDatabase
import com.clipbook.core.data.repository.RoomClipBookRepository
import com.clipbook.feature.player.PlayerRoute
import com.clipbook.feature.segments.SegmentListRoute

@Composable
fun ClipBookApp() {
    ClipBookTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val context = LocalContext.current
            val database = remember(context) {
                Room.databaseBuilder(
                    context.applicationContext,
                    ClipBookDatabase::class.java,
                    "clipbook.db",
                ).build()
            }
            val repository = remember(database) {
                RoomClipBookRepository(database.clipBookDao())
            }
            val billingRepository = remember(context) {
                PlayBillingRepository(context.applicationContext)
            }
            val billingState by billingRepository.state.collectAsState()
            val savedSegments by repository.observeSegments().collectAsState(initial = emptyList())
            LaunchedEffect(billingRepository) {
                billingRepository.startConnection()
            }
            DisposableEffect(billingRepository) {
                onDispose {
                    billingRepository.release()
                }
            }
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            val tabRoutes = remember {
                ClipBookDestination.entries.map { it.route }.toSet()
            }
            val showBottomBar = currentRoute in tabRoutes
            val priceLabel = billingState.product?.formattedPrice?.takeIf { it.isNotBlank() }

            Scaffold(
                bottomBar = {
                    if (showBottomBar) {
                        NavigationBar {
                            ClipBookDestination.entries.forEach { destination ->
                                NavigationBarItem(
                                    selected = currentRoute == destination.route,
                                    onClick = {
                                        navController.navigate(destination.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = when (destination) {
                                                ClipBookDestination.Home -> Icons.Outlined.Home
                                                ClipBookDestination.Segments -> Icons.Outlined.List
                                                ClipBookDestination.Settings -> Icons.Outlined.Settings
                                            },
                                            contentDescription = destination.label,
                                        )
                                    },
                                    label = { Text(destination.label) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = ClipBookDestination.Home.route,
                    modifier = Modifier.padding(padding),
                ) {
                    composable(ClipBookDestination.Home.route) {
                        HomeRoute(
                            repository = repository,
                            entitlement = billingState.entitlement,
                            savedSegmentCount = savedSegments.size,
                            onOpenPlayer = { audioSourceId ->
                                navController.navigate(ClipBookRoutes.player(audioSourceId))
                            },
                        )
                    }
                    composable(
                        route = ClipBookRoutes.Player,
                        arguments = listOf(
                            navArgument("audioSourceId") { type = NavType.StringType },
                            navArgument("segmentId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                        ),
                    ) { backStackEntry ->
                        val audioSourceId = ClipBookRoutes.decodeNavArg(
                            backStackEntry.arguments?.getString("audioSourceId").orEmpty(),
                        )
                        val segmentId = backStackEntry.arguments?.getString("segmentId")?.let {
                            ClipBookRoutes.decodeNavArg(it)
                        }
                        PlayerRoute(
                            repository = repository,
                            entitlement = billingState.entitlement,
                            savedSegmentCount = savedSegments.size,
                            initialAudioSourceId = audioSourceId,
                            initialSegmentId = segmentId,
                            priceLabel = priceLabel,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenSegments = {
                                navController.navigate(ClipBookDestination.Segments.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenPro = {
                                navController.navigate(ClipBookDestination.Settings.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onRestorePurchases = billingRepository::restorePurchases,
                        )
                    }
                    composable(ClipBookDestination.Segments.route) {
                        SegmentListRoute(
                            repository = repository,
                            entitlement = billingState.entitlement,
                            savedSegmentCount = savedSegments.size,
                            onOpenHome = {
                                navController.navigate(ClipBookDestination.Home.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenPlayer = { audioSourceId, segmentId ->
                                navController.navigate(ClipBookRoutes.player(audioSourceId, segmentId))
                            },
                        )
                    }
                    composable(ClipBookDestination.Settings.route) {
                        SettingsRoute(
                            billingState = billingState,
                            savedSegmentCount = savedSegments.size,
                            onBuyPro = billingRepository::launchPurchase,
                            onRestorePurchases = billingRepository::restorePurchases,
                        )
                    }
                }
            }
        }
    }
}
