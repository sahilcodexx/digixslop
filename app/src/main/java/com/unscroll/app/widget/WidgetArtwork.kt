@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.unscroll.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.unscroll.app.ui.drawBuddy
import com.unscroll.app.ui.drawFlower

/** Draw the actual app artwork without creating a separate Compose UI or a new illustration. */
internal fun widgetArtwork(context: Context,flower: Boolean,ink: Color,paper: Color): Bitmap {
    val density=context.resources.displayMetrics.density
    val bitmap=Bitmap.createBitmap((96*density).toInt(),((if(flower) 118 else 136)*density).toInt(),Bitmap.Config.ARGB_8888)
    CanvasDrawScope().draw(Density(density),LayoutDirection.Ltr,Canvas(bitmap.asImageBitmap()),Size(bitmap.width.toFloat(),bitmap.height.toFloat())) {
        if(flower) drawFlower(ink.copy(alpha=.45f),paper) else drawBuddy(Color(0xFF30B4DB),ink)
    }
    return bitmap
}

/** Material Icons use filled paths; use the same ImageVectors that the app's controls use. */
internal fun widgetIcon(context: Context,icon: ImageVector,ink: Color): Bitmap {
    val density=context.resources.displayMetrics.density
    val bitmap=Bitmap.createBitmap((24*density).toInt(),(24*density).toInt(),Bitmap.Config.ARGB_8888)
    CanvasDrawScope().draw(Density(density),LayoutDirection.Ltr,Canvas(bitmap.asImageBitmap()),Size(bitmap.width.toFloat(),bitmap.height.toFloat())) {
        withTransform({scale(size.width/icon.viewportWidth,size.height/icon.viewportHeight,pivot=Offset.Zero)}) {
            repeat(icon.root.size) { index ->
                val path=icon.root[index] as VectorPath
                if(path.fill!=null) drawPath(PathParser().addPathNodes(path.pathData).toPath(),ink.copy(alpha=ink.alpha*path.fillAlpha))
            }
        }
    }
    return bitmap
}
