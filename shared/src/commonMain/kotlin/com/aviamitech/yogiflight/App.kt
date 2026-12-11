package com.aviamitech.yogiflight

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import com.aviamitech.yogiflight.ui.HomeScreen
import com.aviamitech.yogiflight.ui.SettingsScreen
import com.aviamitech.yogiflight.ui.SplashScreen
import com.aviamitech.yogiflight.ui.YogiFlightTheme

/** The whole app, shared by Android and iPhone. Each phone passes in its own [Platform]. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun App(platform: Platform) {
    val model = remember { AppModel(platform) }
    val state by model.state.collectAsState()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // Shown each time the app starts afresh, but not again when the phone is turned sideways.
    var showSplash by rememberSaveable { mutableStateOf(true) }

    YogiFlightTheme {
        BackHandler(enabled = showSettings) { showSettings = false }
        if (showSplash) {
            SplashScreen(onDone = { showSplash = false })
        } else if (showSettings) {
            SettingsScreen(model, state, onBack = { showSettings = false })
        } else {
            HomeScreen(model, state, onOpenSettings = { showSettings = true })
        }
    }
}
