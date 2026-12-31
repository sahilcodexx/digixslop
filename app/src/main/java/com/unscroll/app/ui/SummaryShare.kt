package com.unscroll.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.*
import androidx.core.content.FileProvider
import com.unscroll.app.domain.UsageSnapshot
import com.unscroll.app.domain.durationLabel
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Renders a local-only pastel weekly summary PNG and opens Android's share sheet. */
internal fun shareWeeklySummary(
    context: Context,
    week: List<Pair<LocalDate, UsageSnapshot>>,
    averageMs: Long,
    goalDays: Int,
    recordedDays: Int,
    topApp: String?
) {
    if (week.isEmpty()) return
    val width = 1080
    val height = 1080
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.parseColor("#EEF2F4"))

    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFFFFF") }
    canvas.drawRoundRect(RectF(64f, 64f, width - 64f, height - 64f), 64f, 64f, cardPaint)

    val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#97CEE2") }
    canvas.drawRoundRect(RectF(108f, 108f, width - 108f, 410f), 48f, 48f, heroPaint)

    val ink = Color.parseColor("#201B23")
    val muted = Color.parseColor("#5E5A63")
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; textSize = 42f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; textSize = 112f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 36f }
    val range = "${week.first().first.format(DateTimeFormatter.ofPattern("d MMM"))} – ${week.last().first.format(DateTimeFormatter.ofPattern("d MMM"))}"

    canvas.drawText("digixslop · $range", 156f, 186f, titlePaint)
    canvas.drawText(durationLabel(averageMs), 156f, 314f, bigPaint)
    canvas.drawText("daily average", 156f, 368f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#122D38"); textSize = 34f })

    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D6B8F2") }
    val goalText = if (recordedDays > 0) "$goalDays of $recordedDays days within goal" else "First week starting"
    val pillWidth = titlePaint.measureText(goalText) + 72f
    canvas.drawRoundRect(RectF(108f, 456f, 108f + pillWidth, 536f), 40f, 40f, pillPaint)
    canvas.drawText(goalText, 144f, 509f, Paint(titlePaint).apply { textSize = 34f })

    val peak = (week.maxOfOrNull { it.second.totalMs } ?: 0L).coerceAtLeast(1L)
    val chartTop = 600f
    val chartBottom = 830f
    val slot = (width - 216f) / week.size
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#97CEE2") }
    val peakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#285E73") }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 30f; textAlign = Paint.Align.CENTER }
    val dayFmt = DateTimeFormatter.ofPattern("EE")
    week.forEachIndexed { index, (date, snap) ->
        val cx = 108f + slot * index + slot / 2f
        val barWidth = 56f
        val ratio = snap.totalMs.toFloat() / peak
        if (snap.totalMs > 0L) {
            val top = chartBottom - ((chartBottom - chartTop) * ratio).coerceAtLeast(12f)
            canvas.drawRoundRect(RectF(cx - barWidth / 2f, top, cx + barWidth / 2f, chartBottom), 28f, 28f,
                if (snap.totalMs == peak) peakPaint else barPaint)
        }
        canvas.drawText(date.format(dayFmt), cx, chartBottom + 48f, labelPaint)
    }

    topApp?.let {
        canvas.drawText("Most used: $it", 108f, 948f, bodyPaint)
    }
    canvas.drawText("Tracked privately on-device with digixslop", 108f, 992f, Paint(bodyPaint).apply { textSize = 26f })

    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "unscroll-weekly-summary.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share weekly summary"))
}
