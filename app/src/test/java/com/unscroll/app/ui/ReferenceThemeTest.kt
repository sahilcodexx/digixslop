package com.unscroll.app.ui

import androidx.compose.ui.graphics.luminance
import com.unscroll.app.data.Preferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceThemeTest {
    @Test fun actionInkStaysReadableAcrossWallpaperTones() {
        (0..255).forEach { shade ->
            val background=androidx.compose.ui.graphics.Color(shade,shade,shade)
            val ink=contrastingInk(background)
            val ratio=(maxOf(background.luminance(),ink.luminance())+.05f)/(minOf(background.luminance(),ink.luminance())+.05f)
            assertTrue("Shade $shade contrast is $ratio",ratio>=4.5f)
        }
    }

    @Test fun referencePaletteIsTheDefault() {
        assertEquals("light",Preferences().theme)
        assertFalse(Preferences().dynamic)
    }

    @Test fun cardAndActionTextHaveReadableContrastInBothThemes() {
        listOf(ReferenceLight,ReferenceDark).forEach { colors ->
            listOf(
                colors.primary to colors.onPrimary,
                colors.primaryContainer to colors.onPrimaryContainer,
                colors.secondaryContainer to colors.onSecondaryContainer,
                colors.tertiaryContainer to colors.onTertiaryContainer,
                colors.background to colors.onSurface,
                colors.surfaceContainer to colors.onSurface,
                colors.surfaceContainerHigh to featureContentColor(colors,colors.surfaceContainerHigh),
                colors.surfaceContainer to colors.onSurfaceVariant
            ).forEach { (background,text) ->
                val light=maxOf(background.luminance(),text.luminance())
                val dark=minOf(background.luminance(),text.luminance())
                val ratio=(light+.05f)/(dark+.05f)
                assertTrue("Text contrast is $ratio",ratio>=4.5f)
            }
        }
    }
}
