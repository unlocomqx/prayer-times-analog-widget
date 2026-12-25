package io.github.unlocomqx.prayerclock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.time.Duration
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object DialRenderer {
    val FACE = Color.parseColor("#10243A")
    val RING = Color.parseColor("#29425C")
    val MUTED = Color.parseColor("#A9BBCD")
    val IVORY = Color.parseColor("#F4F1E8")
    val GOLD = Color.parseColor("#F2BE5C")

    private const val SIZE = 640
    private const val CENTER = SIZE / 2f
    private const val RING_RADIUS = CENTER * 0.86f
    private const val INNER_RADIUS = CENTER * 0.66f
    private const val BADGE = CENTER * 0.088f

    fun render(schedule: Schedule?, formatTime: (ZonedDateTime) -> String): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

        canvas.drawCircle(CENTER, CENTER, CENTER, fill.apply { color = FACE })
        canvas.drawCircle(CENTER, CENTER, RING_RADIUS, stroke.apply { color = RING; strokeWidth = 6f })

        for (hour in 0 until 12) {
            val major = hour % 3 == 0
            stroke.color = if (major) IVORY else MUTED
            stroke.strokeWidth = if (major) 8f else 4f
            val (x1, y1) = point(hour * 30f, CENTER * 0.73f)
            val (x2, y2) = point(hour * 30f, CENTER * if (major) 0.64f else 0.68f)
            canvas.drawLine(x1, y1, x2, y2, stroke)
        }

        if (schedule == null) {
            text.color = GOLD
            text.textSize = 40f
            canvas.drawText("Set location", CENTER, CENTER * 1.42f, text)
            return bitmap
        }

        val start = angle(schedule.current.time)
        val sweep = Duration.between(schedule.current.time, schedule.next.time).toMinutes() / 2f
        stroke.color = GOLD
        stroke.strokeWidth = 10f
        canvas.drawArc(
            CENTER - RING_RADIUS, CENTER - RING_RADIUS, CENTER + RING_RADIUS, CENTER + RING_RADIUS,
            start - 90f, min(sweep, 360f), false, stroke,
        )

        val placed = mutableListOf<Float>()
        val markers = listOf(schedule.next) + schedule.today.filter { it.prayer != schedule.next.prayer }
        for (marker in markers) {
            val angle = angle(marker.time)
            val crowded = placed.any { separation(it, angle) < 13f }
            if (!crowded) placed += angle
            val (x, y) = point(angle, if (crowded) INNER_RADIUS else RING_RADIUS)
            val isNext = marker === schedule.next
            canvas.drawCircle(x, y, BADGE + 6f, fill.apply { color = FACE })
            canvas.drawCircle(x, y, BADGE, fill.apply { color = if (isNext) GOLD else RING })
            text.color = if (isNext) FACE else IVORY
            text.textSize = 34f
            text.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(marker.prayer.label.take(1), x, y - (text.ascent() + text.descent()) / 2, text)
        }

        val handMidpoint = (start + sweep / 2) % 360f
        val textTop = if (handMidpoint in 90f..270f) 0.60f else 1.31f
        text.color = MUTED
        text.textSize = 36f
        text.typeface = Typeface.DEFAULT
        canvas.drawText(schedule.next.prayer.label, CENTER, CENTER * textTop, text)
        text.color = GOLD
        text.textSize = 54f
        text.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText(formatTime(schedule.next.time), CENTER, CENTER * (textTop + 0.17f), text)
        return bitmap
    }

    private fun angle(time: ZonedDateTime) = (time.hour % 12) * 30f + time.minute / 2f

    private fun separation(a: Float, b: Float): Float {
        val difference = abs(a - b) % 360f
        return min(difference, 360f - difference)
    }

    private fun point(angle: Float, radius: Float): Pair<Float, Float> {
        val radians = Math.toRadians(angle.toDouble())
        return CENTER + radius * sin(radians).toFloat() to CENTER - radius * cos(radians).toFloat()
    }
}
