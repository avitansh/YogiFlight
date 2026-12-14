package com.aviamitech.yogiflight.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

const val DEDICATION =
    "This app helps families whose members travel often receive updates from the traveler. " +
        "Thanks to Yogi for help.\nCopyright Aviamitech, 2026."

const val SPLASH_CREDIT = "This app is designed and developed by Yogi and team and published by Aviamitech."

/** The page colour of the whole app in light mode: main page, Settings and the opening screen. */
val AppBackground = Color(0xFFE6D3B8)
val SplashText = Color(0xFF3E2723)
val SplashBar = Color(0xFF6F4E37)

// One fixed brown palette, so the app looks the same on every phone.
private val LightColors = lightColorScheme(
    primary = Color(0xFF6F4E37),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDBFA3),
    onPrimaryContainer = Color(0xFF2B1708),
    secondary = Color(0xFF75584A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6CBB3),
    onSecondaryContainer = Color(0xFF2B160A),
    background = AppBackground,
    onBackground = Color(0xFF211A15),
    surface = AppBackground,
    onSurface = Color(0xFF211A15),
    surfaceVariant = Color(0xFFD6C2A6),
    onSurfaceVariant = Color(0xFF50443B),
    outline = Color(0xFF76685D),
    outlineVariant = Color(0xFFBFA687),
    surfaceContainerLowest = Color(0xFFFFF8F1),
    surfaceContainerLow = Color(0xFFF6EADD),
    surfaceContainer = Color(0xFFF4E7D9),
    surfaceContainerHigh = Color(0xFFF7ECE0),
    surfaceContainerHighest = Color(0xFFD3BFA4),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE3BFA0),
    onPrimary = Color(0xFF422B17),
    primaryContainer = Color(0xFF5A4030),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFFD9C2B2),
    onSecondary = Color(0xFF3B2D23),
    secondaryContainer = Color(0xFF534338),
    onSecondaryContainer = Color(0xFFF6DECD),
    background = Color(0xFF19120D),
    onBackground = Color(0xFFEEE0D6),
    surface = Color(0xFF19120D),
    onSurface = Color(0xFFEEE0D6),
    surfaceVariant = Color(0xFF50443B),
    onSurfaceVariant = Color(0xFFD4C4B7),
    outline = Color(0xFF9D8E82),
    outlineVariant = Color(0xFF50443B),
    surfaceContainerLowest = Color(0xFF130D08),
    surfaceContainerLow = Color(0xFF211A15),
    surfaceContainer = Color(0xFF261E18),
    surfaceContainerHigh = Color(0xFF302822),
    surfaceContainerHighest = Color(0xFF3C332C),
)

@Composable
fun YogiFlightTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}

/** The coloured top bar. Its text is light in both modes, to match the status bar icons above it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun appBarColors(): TopAppBarColors {
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val content = if (dark) scheme.onPrimaryContainer else scheme.onPrimary
    return TopAppBarDefaults.topAppBarColors(
        containerColor = if (dark) scheme.primaryContainer else scheme.primary,
        titleContentColor = content,
        navigationIconContentColor = content,
        actionIconContentColor = content,
    )
}
