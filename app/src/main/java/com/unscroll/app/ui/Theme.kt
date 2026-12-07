@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.ui.text.ExperimentalTextApi::class)
package com.unscroll.app.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.unscroll.app.R
import androidx.core.view.WindowCompat
import com.unscroll.app.data.Preferences

internal val ReferenceLight = lightColorScheme(
    primary=Color(0xFF291C30), onPrimary=Color.White,
    primaryContainer=Color(0xFFD6B8F2), onPrimaryContainer=Color(0xFF24172C),
    secondary=Color(0xFF73515D), onSecondary=Color.White,
    secondaryContainer=Color(0xFFF9C2D2), onSecondaryContainer=Color(0xFF301923),
    tertiary=Color(0xFF285E73), onTertiary=Color.White,
    tertiaryContainer=Color(0xFF97CEE2), onTertiaryContainer=Color(0xFF122D38),
    background=Color(0xFFEEF2F4), onBackground=Color(0xFF201B23),
    surface=Color(0xFFEEF2F4), onSurface=Color(0xFF201B23),
    surfaceContainerLowest=Color.White, surfaceContainerLow=Color(0xFFF8FAFB),
    surfaceContainer=Color.White, surfaceContainerHigh=Color(0xFFC3CBEF),
    surfaceContainerHighest=Color(0xFFE4E8ED),
    onSurfaceVariant=Color(0xFF5E5A63), outline=Color(0xFF79747E), outlineVariant=Color(0xFFD5D8DF)
)
internal val ReferenceDark = darkColorScheme(
    primary=Color(0xFFCDB5EC), onPrimary=Color(0xFF281D36),
    primaryContainer=Color(0xFFBFAEDB), onPrimaryContainer=Color(0xFF2C2138),
    secondary=Color(0xFFE5BACA), onSecondary=Color(0xFF3B2430),
    secondaryContainer=Color(0xFFD5ABB8), onSecondaryContainer=Color(0xFF301923),
    tertiary=Color(0xFFA7D2E1), onTertiary=Color(0xFF153541),
    tertiaryContainer=Color(0xFF91BBCB), onTertiaryContainer=Color(0xFF162F39),
    background=Color(0xFF15151B), surface=Color(0xFF15151B),
    onBackground=Color(0xFFEEEAF2), onSurface=Color(0xFFEEEAF2),
    surfaceContainerLowest=Color(0xFF19191F), surfaceContainerLow=Color(0xFF1D1D25),
    surfaceContainer=Color(0xFF24232C), surfaceContainerHigh=Color(0xFFACB7DA),
    surfaceContainerHighest=Color(0xFF34343F),
    onSurfaceVariant=Color(0xFFB9B7C5), outlineVariant=Color(0xFF41414C)
)

internal fun contrastingInk(background: Color): Color {
    val ink=Color(0xFF201B23)
    val luminance=background.luminance()
    return when {
        (luminance+.05f)/(ink.luminance()+.05f)>=4.5f -> ink
        1.05f/(luminance+.05f)>=4.5f -> Color.White
        else -> Color.Black
    }
}

internal fun featureContentColor(colors: ColorScheme,background: Color): Color = when(background) {
    colors.primaryContainer -> colors.onPrimaryContainer
    colors.secondaryContainer -> colors.onSecondaryContainer
    colors.tertiaryContainer -> colors.onTertiaryContainer
    else -> contrastingInk(background)
}

@Composable internal fun cardButtonColors(): ButtonColors {
    val ink=LocalContentColor.current
    return ButtonDefaults.buttonColors(containerColor=ink,contentColor=contrastingInk(ink))
}

private val Manrope = FontFamily(*listOf(400,500,600,700).map { weight ->
    Font(R.font.manrope,weight=FontWeight(weight),variationSettings=FontVariation.Settings(FontVariation.weight(weight)))
}.toTypedArray())

private fun typeStyle(size: Int,line: Int,weight: FontWeight=FontWeight.Normal) = TextStyle(
    fontFamily=Manrope,fontWeight=weight,fontSize=size.sp,lineHeight=line.sp,letterSpacing=0.sp
)
private val AppTypography = Typography(
    displayLarge=typeStyle(64,72,FontWeight.Medium).copy(letterSpacing=(-2).sp,fontFeatureSettings="tnum"),
    displayMedium=typeStyle(46,54,FontWeight.Medium).copy(letterSpacing=(-1.5).sp,fontFeatureSettings="tnum"),
    displaySmall=typeStyle(38,46,FontWeight.Medium).copy(letterSpacing=(-1).sp,fontFeatureSettings="tnum"),
    headlineLarge=typeStyle(30,38,FontWeight.Medium),
    headlineMedium=typeStyle(26,34,FontWeight.Medium),
    headlineSmall=typeStyle(23,30,FontWeight.Medium),
    titleLarge=typeStyle(20,28,FontWeight.Medium),
    titleMedium=typeStyle(15,22,FontWeight.Medium),
    titleSmall=typeStyle(14,20,FontWeight.Medium),
    bodyLarge=typeStyle(15,23),bodyMedium=typeStyle(13,21),bodySmall=typeStyle(12,18),
    labelLarge=typeStyle(14,20,FontWeight.Medium),
    labelMedium=typeStyle(12,18,FontWeight.Medium),labelSmall=typeStyle(11,16,FontWeight.Medium)
)

internal fun appColorScheme(context: android.content.Context,preferences: Preferences,dark: Boolean): ColorScheme {
    var colors = if (preferences.dynamic && Build.VERSION.SDK_INT >= 31) {
        if(dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if(dark) ReferenceDark else ReferenceLight
    if (dark && preferences.trueBlack) colors = colors.copy(background=Color.Black, surface=Color.Black)
    return colors
}

@Composable fun UnscrollTheme(preferences: Preferences = Preferences(), content: @Composable () -> Unit) {
    val dark = when(preferences.theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    val context = LocalContext.current
    val colors=appColorScheme(context,preferences,dark)
    val view=LocalView.current
    if(!view.isInEditMode) SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window,view).apply {
                isAppearanceLightStatusBars=!dark
                isAppearanceLightNavigationBars=!dark
            }
        }
    }
    MaterialExpressiveTheme(colorScheme=colors, motionScheme=AppMotion, typography=AppTypography,
        shapes=Shapes(medium=RoundedCornerShape(24.dp),large=RoundedCornerShape(32.dp),extraLarge=RoundedCornerShape(36.dp)),
    ) {
        // Hover stays flat; tap and keyboard-focus feedback remain available.
        CompositionLocalProvider(LocalRippleConfiguration provides RippleConfiguration(
            rippleAlpha=RippleAlpha(draggedAlpha=.04f,focusedAlpha=.12f,hoveredAlpha=0f,pressedAlpha=.06f)
        ),content=content)
    }
}
