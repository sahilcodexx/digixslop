package com.unscroll.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LocalRestrictedApps=staticCompositionLocalOf<Set<String>> { emptySet() }

internal object IconCache {
    private val cache=LruCache<String,Bitmap>(64)
    fun load(context: Context,packageName: String): Bitmap? {
        cache.get(packageName)?.let { return it }
        return runCatching {
            val drawable=context.packageManager.getApplicationIcon(packageName)
            val bitmap=Bitmap.createBitmap(144,144,Bitmap.Config.ARGB_8888)
            drawable.setBounds(0,0,144,144); drawable.draw(Canvas(bitmap)); cache.put(packageName,bitmap); bitmap
        }.getOrNull()
    }
}
@Composable fun AppIcon(packageName: String,label: String,grayscale: Boolean=false,size: Dp=48.dp) {
    val muted=grayscale || packageName in LocalRestrictedApps.current
    val context=LocalContext.current.applicationContext
    val icon by produceState<Bitmap?>(null,packageName) { value=withContext(Dispatchers.IO) { IconCache.load(context,packageName) } }
    Box(Modifier.size(size).semantics { if(muted) stateDescription="Blocked" }) {
    Surface(shape=MaterialTheme.shapes.medium,color=if(muted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.secondaryContainer,modifier=Modifier.matchParentSize()) {
        val bitmap=icon
        if(bitmap!=null) Image(bitmap.asImageBitmap(),null,colorFilter=if(muted) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null) else Box(contentAlignment=Alignment.Center) {Text(label.take(1).uppercase(),style=if(size<36.dp) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleLarge)}
    }
    if(muted && size>=36.dp) Surface(color=MaterialTheme.colorScheme.onSurface,contentColor=MaterialTheme.colorScheme.surface,
        shape=CircleShape,modifier=Modifier.align(Alignment.BottomEnd).size(20.dp)) {
        Icon(Icons.Rounded.Lock,null,Modifier.padding(3.dp))
    }
    }
}
