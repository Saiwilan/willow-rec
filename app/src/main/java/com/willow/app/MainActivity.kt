package com.willow.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.willow.app.ui.components.FloatingNavBar
import com.willow.app.ui.components.RecordingPillControls
import com.willow.app.ui.detail.DetailScreen
import com.willow.app.ui.library.LibraryScreen
import com.willow.app.ui.record.RecordScreen
import com.willow.app.ui.search.SearchScreen
import com.willow.app.ui.settings.AboutSettingsScreen
import com.willow.app.ui.settings.AssistantSettingsScreen
import com.willow.app.ui.settings.EngineSettingsScreen
import com.willow.app.ui.settings.RambellerSettingsScreen
import com.willow.app.ui.settings.SettingsRoutes
import com.willow.app.ui.settings.SettingsScreen
import com.willow.app.ui.theme.WillowTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val openRecording = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            WillowTheme {
                WillowNav(openRecording)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            val app = application as WillowApp
            if (app.recorder.isRunning) {
                app.recorder.stop()
            }
        }
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        intent?.getStringExtra(EXTRA_OPEN_RECORDING)?.let { openRecording.value = it }
    }

    companion object {
        const val EXTRA_OPEN_RECORDING = "openRecordingId"
    }
}

@Composable
private fun WillowNav(openRecording: MutableStateFlow<String?>) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "library"
    var recordingControls by remember { mutableStateOf<RecordingPillControls?>(null) }

    LaunchedEffect(openRecording) {
        openRecording.collect { id ->
            if (id != null) {
                navController.navigate("detail/$id")
                openRecording.value = null
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        NavHost(
            navController = navController,
            startDestination = "library",
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                val targetRoute = targetState.destination.route.orEmpty()
                if (targetRoute.startsWith("settings/") || targetRoute.startsWith("detail/")) {
                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 5 } +
                        fadeIn(tween(220))
                } else {
                    fadeIn(tween(200))
                }
            },
            exitTransition = {
                val targetRoute = targetState.destination.route.orEmpty()
                if (targetRoute.startsWith("settings/") || targetRoute.startsWith("detail/")) {
                    slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 8 } +
                        fadeOut(tween(180))
                } else {
                    fadeOut(tween(160))
                }
            },
            popEnterTransition = {
                val initialRoute = initialState.destination.route.orEmpty()
                if (initialRoute.startsWith("settings/") || initialRoute.startsWith("detail/")) {
                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 6 } +
                        fadeIn(tween(220))
                } else {
                    fadeIn(tween(200))
                }
            },
            popExitTransition = {
                val initialRoute = initialState.destination.route.orEmpty()
                if (initialRoute.startsWith("settings/") || initialRoute.startsWith("detail/")) {
                    slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 5 } +
                        fadeOut(tween(180))
                } else {
                    fadeOut(tween(160))
                }
            },
        ) {
            composable("library") {
                LibraryScreen(
                    onOpenRecording = { id -> navController.navigate("detail/$id") },
                )
            }
            composable("search") {
                SearchScreen(
                    onOpenRecording = { id -> navController.navigate("detail/$id") },
                )
            }
            composable("record") {
                RecordScreen(
                    onSaved = { id ->
                        navController.popBackStack()
                        navController.navigate("detail/$id")
                    },
                    onCancelled = { navController.popBackStack() },
                    onConfigureRambeller = { navController.navigate(SettingsRoutes.RAMBLER) },
                    onBindControls = { controls -> recordingControls = controls },
                )
            }
            composable("detail/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                DetailScreen(
                    recordingId = id,
                    onBack = { navController.popBackStack() },
                    onDeleted = { navController.popBackStack() },
                    onConfigureRambeller = { navController.navigate(SettingsRoutes.RAMBLER) },
                )
            }
            composable(SettingsRoutes.HUB) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCategory = { route -> navController.navigate(route) { launchSingleTop = true } },
                )
            }
            composable(SettingsRoutes.ASSISTANT) {
                AssistantSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(SettingsRoutes.ENGINE) {
                EngineSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(SettingsRoutes.RAMBLER) {
                RambellerSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(SettingsRoutes.ABOUT) {
                AboutSettingsScreen(onBack = { navController.popBackStack() })
            }
        }

        FloatingNavBar(
            current = currentRoute,
            onNavigate = { target ->
                when (target) {
                    "record" -> if (currentRoute != "record") {
                        navController.navigate("record") { launchSingleTop = true }
                    }

                    "library" -> if (currentRoute != "library") {
                        navController.navigate("library") {
                            popUpTo("library") { inclusive = false }
                            launchSingleTop = true
                        }
                    }

                    "settings" -> if (currentRoute != SettingsRoutes.HUB) {
                        if (currentRoute.startsWith("settings/")) {
                            navController.popBackStack(SettingsRoutes.HUB, inclusive = false)
                        } else {
                            navController.navigate(SettingsRoutes.HUB) {
                                popUpTo("library") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    "search" -> if (currentRoute != "search") {
                        navController.navigate("search") {
                            popUpTo("library") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            },
            recordingControls = if (currentRoute == "record") recordingControls else null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        )
    }
}
