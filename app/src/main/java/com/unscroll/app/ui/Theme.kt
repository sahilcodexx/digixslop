package com.unscroll.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF466449),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8EAC7),
    onPrimaryContainer = Color(0xFF12351B),
    background = Color(0xFFF7F9F2),
    surface = Color(0xFFF7F9F2),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA8CEA5),
    onPrimary = Color(0xFF18391F),
    primaryContainer = Color(0xFF2E4D32),
    onPrimaryContainer = Color(0xFFC8EAC7),
    background = Color(0xFF10150F),
    surface = Color(0xFF10150F),
)

@Composable
fun UnscrollTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
}
