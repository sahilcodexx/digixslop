package com.unscroll.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.unscroll.app.data.Preferences
private val Light = lightColorScheme(primary=Color(0xFF466449), onPrimary=Color.White, primaryContainer=Color(0xFFC8EAC7), onPrimaryContainer=Color(0xFF12351B), secondaryContainer=Color(0xFFE1E8DA), background=Color(0xFFF7F9F2), surface=Color(0xFFF7F9F2), surfaceContainer=Color(0xFFEBEFE5), surfaceContainerHigh=Color(0xFFE5E9DF))
private val Dark = darkColorScheme(primary=Color(0xFFA8CEA5), onPrimary=Color(0xFF18391F), primaryContainer=Color(0xFF2E4D32), onPrimaryContainer=Color(0xFFC8EAC7), background=Color(0xFF10150F), surface=Color(0xFF10150F), surfaceContainer=Color(0xFF1C221A), surfaceContainerHigh=Color(0xFF272D25))
@Composable fun UnscrollTheme(preferences: Preferences = Preferences(), content: @Composable () -> Unit) {
    val dark = when(preferences.theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    val context = LocalContext.current
    var colors = if (preferences.dynamic && Build.VERSION.SDK_INT >= 31) { if(dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context) } else if(dark) Dark else Light
    if (dark && preferences.trueBlack) colors = colors.copy(background=Color.Black, surface=Color.Black)
    MaterialTheme(colorScheme=colors, typography=Typography(), content=content)
}
