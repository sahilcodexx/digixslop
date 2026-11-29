package com.unscroll.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object IconCache {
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
@Composable fun AppIcon(packageName: String,label: String) {
    val context=LocalContext.current.applicationContext
    val icon by produceState<Bitmap?>(null,packageName) { value=withContext(Dispatchers.IO) { IconCache.load(context,packageName) } }
    Surface(shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.secondaryContainer,modifier=Modifier.size(48.dp)) {
        val bitmap=icon
        if(bitmap!=null) Image(bitmap.asImageBitmap(),null) else Box(contentAlignment=Alignment.Center) {Text(label.take(1).uppercase(),style=MaterialTheme.typography.titleLarge)}
    }
}
