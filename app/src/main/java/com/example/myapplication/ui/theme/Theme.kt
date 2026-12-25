package com.example.myapplication.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val PowerLogColorScheme = lightColorScheme(
    primary = PowerLogCharcoal,
    onPrimary = PowerLogWhite,
    primaryContainer = PowerLogPressed,
    onPrimaryContainer = PowerLogCharcoal,
    secondary = PowerLogMuted,
    onSecondary = PowerLogWhite,
    secondaryContainer = PowerLogPressed,
    onSecondaryContainer = PowerLogCharcoal,
    tertiary = PowerLogGreen,
    onTertiary = PowerLogWhite,
    background = PowerLogWhite,
    onBackground = PowerLogCharcoal,
    surface = PowerLogWhite,
    onSurface = PowerLogCharcoal,
    surfaceVariant = PowerLogWhite,
    onSurfaceVariant = PowerLogMuted,
    surfaceContainer = PowerLogWhite,
    surfaceContainerLow = PowerLogWhite,
    surfaceContainerLowest = PowerLogWhite,
    surfaceContainerHigh = PowerLogWhite,
    surfaceContainerHighest = PowerLogWhite,
    outline = PowerLogDivider,
    outlineVariant = PowerLogDivider,
)

@Composable
fun PowerLogTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = PowerLogColorScheme,
        typography = PowerLogTypography,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    PowerLogTheme(content = content)
}
