package com.unscroll.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.unscroll.app.R
import com.unscroll.app.domain.UsageSnapshot
import com.unscroll.app.domain.durationLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Renders a local-only weekly summary PNG off the UI thread and opens Android's share sheet. */
internal suspend fun shareWeeklySummary(
    context: Context,
    week: List<Pair<LocalDate, UsageSnapshot>>,
    averageMs: Long,
    goalDays: Int,
    recordedDays: Int,
    topApp: String?,
    dark: Boolean = false
) {
    if (week.isEmpty()) return
    val uri = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1080
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bg = Color.parseColor(if (dark) "#15151B" else "#EEF2F4")
        val card = Color.parseColor(if (dark) "#24232C" else "#FFFFFF")
        val hero = Color.parseColor(if (dark) "#91BBCB" else "#97CEE2")
        val pill = Color.parseColor(if (dark) "#BFAEDB" else "#D6B8F2")
        val ink = Color.parseColor(if (dark) "#EEEAF2" else "#201B23")
        val heroInk = Color.parseColor(if (dark) "#162F39" else "#122D38")
        val muted = Color.parseColor(if (dark) "#B9B7C5" else "#5E5A63")
        val bar = Color.parseColor(if (dark) "#91BBCB" else "#97CEE2")
        val peakBar = Color.parseColor(if (dark) "#A7D2E1" else "#285E73")
        val font = runCatching { ResourcesCompat.getFont(context, R.font.manrope) }.getOrNull() ?: Typeface.DEFAULT

        canvas.drawColor(bg)
        canvas.drawRoundRect(RectF(64f, 64f, width - 64f, height - 64f), 64f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = card })
        canvas.drawRoundRect(RectF(108f, 108f, width - 108f, 410f), 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hero })

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = heroInk; textSize = 42f; typeface = Typeface.create(font, Typeface.BOLD) }
        val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = heroInk; textSize = 112f; typeface = Typeface.create(font, Typeface.BOLD) }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 36f; typeface = font }
        val range = "${week.first().first.format(DateTimeFormatter.ofPattern("d MMM"))} – ${week.last().first.format(DateTimeFormatter.ofPattern("d MMM"))}"

        canvas.drawText("digixslop · $range", 156f, 186f, titlePaint)
        canvas.drawText(durationLabel(averageMs), 156f, 314f, bigPaint)
        canvas.drawText("daily average", 156f, 368f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = heroInk; textSize = 34f; typeface = font })

        val goalText = if (recordedDays > 0) "$goalDays of $recordedDays days within goal" else "First week starting"
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pill }
        val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(if (dark) "#2C2138" else "#24172C"); textSize = 34f; typeface = Typeface.create(font, Typeface.BOLD) }
        val pillWidth = goalPaint.measureText(goalText) + 72f
        canvas.drawRoundRect(RectF(108f, 456f, 108f + pillWidth.coerceAtMost(width - 216f), 536f), 40f, 40f, pillPaint)
        canvas.drawText(goalText, 144f, 509f, goalPaint)

        val peak = (week.maxOfOrNull { it.second.totalMs } ?: 0L).coerceAtLeast(1L)
        val chartTop = 600f
        val chartBottom = 830f
        val slot = (width - 216f) / week.size
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bar }
        val peakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = peakBar }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 30f; textAlign = Paint.Align.CENTER; typeface = font }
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
            val clipped = TextUtils.ellipsize("Most used: $it", bodyPaint, width - 216f, TextUtils.TruncateAt.END).toString()
            canvas.drawText(clipped, 108f, 948f, TextPaint(bodyPaint).apply { color = ink })
        }
        canvas.drawText("Tracked privately on-device with digixslop", 108f, 992f, Paint(bodyPaint).apply { textSize = 26f })

        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "digixslop-weekly-summary.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share weekly summary"))
}
