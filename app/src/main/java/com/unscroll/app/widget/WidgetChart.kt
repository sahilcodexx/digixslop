package com.unscroll.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

internal fun parseWidgetHours(value: String?): List<Long>? {
    val values=value?.split(',')?.map { it.toLongOrNull() ?: return null } ?: return null
    return values.takeIf { it.size==24 && it.all { hour -> hour>=0 } }
}

/** Native RemoteViews image, drawn from the same hourly readings as the app. */
internal fun widgetChart(context: Context,hours: List<Long>,peakInk: Int,barInk: Int): Bitmap {
    val density=context.resources.displayMetrics.density
    val width=(320*density).toInt()
    val height=(56*density).toInt()
    val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=barInk }
    val peak=(hours.maxOrNull() ?: 0).coerceAtLeast(1)
    val plotHeight=height.toFloat()
    val slot=width/24f
    val barWidth=slot*.65f
    hours.forEachIndexed { index,value ->
        if(value>0) {
            val barHeight=(value.toFloat()/peak*plotHeight).coerceAtLeast(density)
            paint.color=if(value==peak) peakInk else barInk
            val left=index*slot+(slot-barWidth)/2
            canvas.drawRoundRect(left,plotHeight-barHeight,left+barWidth,plotHeight,barWidth/2,barWidth/2,paint)
        }
    }
    return bitmap
}
