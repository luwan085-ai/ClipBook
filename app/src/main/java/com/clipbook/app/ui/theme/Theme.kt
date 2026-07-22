package com.clipbook.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = ClipBookBlue,
    onPrimary = Color.White,
    primaryContainer = ClipBookBlueContainer,
    onPrimaryContainer = ClipBookBlueDark,
    secondary = ClipBookAmber,
    onSecondary = Color.Black,
    secondaryContainer = ClipBookAmberContainer,
    onSecondaryContainer = ClipBookAmberDark,
    background = ClipBookSurface,
    surface = Color.White,
    surfaceVariant = Color(0xFFE8EDF3),
    onSurface = Color(0xFF1A2332),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFB3261E),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4DA3FF),
    onPrimary = Color(0xFF001A33),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFDCE8F7),
    secondary = ClipBookAmber,
    onSecondary = Color(0xFF3E2E00),
    secondaryContainer = Color(0xFF5C4300),
    onSecondaryContainer = ClipBookAmberContainer,
    background = Color(0xFF0F1419),
    surface = Color(0xFF171C22),
    surfaceVariant = Color(0xFF242B33),
    onSurface = Color(0xFFE8EDF3),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    error = Color(0xFFF2B8B5),
)

@Composable
fun ClipBookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClipBookTypography,
        content = content,
    )
}
