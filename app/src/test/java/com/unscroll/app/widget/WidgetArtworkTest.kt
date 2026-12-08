package com.unscroll.app.widget

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.*
import org.junit.Test

class WidgetArtworkTest {
    @Test fun widgetControlsReuseFilledMaterialIconPaths() {
        listOf(Icons.Rounded.NorthEast,Icons.Rounded.Refresh,Icons.Rounded.PlayArrow,Icons.Rounded.Pause,Icons.Rounded.Apps).forEach { icon ->
            assertTrue(icon.root.size>0)
            repeat(icon.root.size) { index ->
                val path=icon.root[index]
                assertTrue(path is VectorPath)
                assertTrue((path as VectorPath).pathData.isNotEmpty())
            }
        }
    }
}
