package com.placeverify.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = PlaceVerifyPrimary,
    onPrimary = PlaceVerifyOnPrimary,
    primaryContainer = PlaceVerifyPrimaryContainer,
    onPrimaryContainer = PlaceVerifyOnPrimaryContainer,
    secondary = PlaceVerifySecondary,
    onSecondary = PlaceVerifyOnSecondary,
    secondaryContainer = PlaceVerifySecondaryContainer,
    onSecondaryContainer = PlaceVerifyOnSecondaryContainer,
    tertiary = PlaceVerifyTertiary,
    onTertiary = PlaceVerifyOnTertiary,
    tertiaryContainer = PlaceVerifyTertiaryContainer,
    onTertiaryContainer = PlaceVerifyOnTertiaryContainer,
    error = PlaceVerifyError,
    onError = PlaceVerifyOnError,
    errorContainer = PlaceVerifyErrorContainer,
    onErrorContainer = PlaceVerifyOnErrorContainer,
    background = PlaceVerifyBackground,
    onBackground = PlaceVerifyOnBackground,
    outline = PlaceVerifyOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = PlaceVerifyDarkPrimary,
    onPrimary = PlaceVerifyDarkOnPrimary,
    primaryContainer = PlaceVerifyDarkPrimaryContainer,
    onPrimaryContainer = PlaceVerifyDarkOnPrimaryContainer,
    background = PlaceVerifyDarkBackground,
    onBackground = PlaceVerifyDarkOnBackground,
    surface = PlaceVerifyDarkSurface,
    outline = PlaceVerifyDarkOutline
)

@Composable
fun PlaceVerifyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
