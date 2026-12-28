package io.github.unlocomqx.prayerclock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.view.View
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class Caption(val icon: Int, val title: String, val value: String, val hourHand: Float, val minuteHand: Float?)

object DialRenderer {
    private const val SIZE = 640
    private const val CENTER = SIZE / 2f
    private const val RING_RADIUS = CENTER * 0.81f
    private const val BADGE_BORDER = 12f
    private const val BADGE_SPACING = 11.5f
    private const val BADGE = CENTER * 0.076f
    private const val NUMBER = 32f
    private const val MIN_ARC = 16f
    private const val ICON = 48
    private const val ICON_GAP = 10f

    fun render(
        context: Context, palette: Palette, schedule: Schedule?, now: ZonedDateTime, showNumbers: Boolean,
        caption: Caption?,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

        fun tick(angle: Float, color: Int, width: Float) {
            stroke.color = color
            stroke.strokeWidth = width
            val (x1, y1) = point(angle, CENTER * 0.975f)
            val (x2, y2) = point(angle, CENTER * 0.935f)
            canvas.drawLine(x1, y1, x2, y2, stroke)
        }

        fun centered(label: String, x: Float, y: Float) =
            canvas.drawText(label, x, y - (text.ascent() + text.descent()) / 2, text)

        canvas.drawCircle(CENTER, CENTER, CENTER, fill.apply { color = palette.face })
        for (minute in 0 until 60) {
            if (minute % 5 == 0) tick(minute * 6f, palette.ink, 6f) else tick(minute * 6f, palette.tick, 4f)
        }
        val markers = schedule?.run { today.map { if (it.prayer == next.prayer) next else it } }.orEmpty()
        val angles = markers.map { angle(it.time) }
        val badgeAngles = spread(angles, BADGE_SPACING)
        text.textSize = 46f
        val hours = if (!showNumbers) emptyList() else (1..12).filter { hour ->
            val clearance = BADGE + BADGE_BORDER + text.measureText(hour.toString()) * 0.3f
            badgeAngles.none { distance(it, hour * 30f) < clearance }
        }
        if (schedule != null) {
            stroke.color = palette.accent
            stroke.strokeWidth = 8f
            val start = angle(now)
            val covers = hours.map { it * 30f to NUMBER } + badgeAngles.map { it to BADGE + BADGE_BORDER }
            val skipped = covers
                .filter { (angle, radius) -> distance(start, angle) < radius + MIN_ARC }
                .map { (angle, _) -> (angle - start).mod(360f) }
                .filter { it < 180f }
                .maxOrNull() ?: 0f
            val sweep = min(minutesRemaining(now, schedule.next.time) / 2f, 360f) - skipped
            if (sweep > 0f) canvas.drawArc(
                CENTER - RING_RADIUS, CENTER - RING_RADIUS, CENTER + RING_RADIUS, CENTER + RING_RADIUS,
                start + skipped - 90f, sweep, false, stroke,
            )
        }
        for (hour in hours) {
            val (x, y) = point(hour * 30f, RING_RADIUS)
            canvas.drawCircle(x, y, NUMBER, fill.apply { color = palette.face })
            text.color = palette.ink
            centered(hour.toString(), x, y)
        }

        if (schedule == null) {
            text.color = palette.accent
            text.textSize = 40f
            canvas.drawText(context.getString(R.string.set_location), CENTER, CENTER * 0.68f, text)
            return bitmap
        }

        val bounds = Rect()
        fill.color = palette.face
        for (badgeAngle in badgeAngles) {
            val (x, y) = point(badgeAngle, RING_RADIUS)
            canvas.drawCircle(x, y, BADGE + BADGE_BORDER, fill)
        }
        markers.forEachIndexed { index, marker ->
            val isTarget = marker.prayer == schedule.target.prayer
            tick(angles[index], palette.accent, 8f)
            val (x, y) = point(badgeAngles[index], RING_RADIUS)
            canvas.drawCircle(x, y, BADGE, fill.apply { color = if (isTarget) palette.accent else palette.badge })
            text.color = if (isTarget) palette.face else palette.accent
            val letter = context.getString(marker.prayer.badge)
            text.textSize = if (letter[0] in 'A'..'Z') 32f else 40f
            text.typeface = Typeface.DEFAULT_BOLD
            text.getTextBounds(letter, 0, letter.length, bounds)
            canvas.drawText(letter, x, y - bounds.exactCenterY(), text)
        }

        if (caption == null) return bitmap
        text.textSize = 66f
        text.typeface = Typeface.DEFAULT_BOLD
        val valueWidth = text.measureText(caption.value)
        text.color = palette.muted
        text.textSize = 42f
        text.typeface = Typeface.DEFAULT
        val halfWidth = max(valueWidth, text.measureText(caption.title) + ICON + ICON_GAP) / 2
        val spot = captionSpot(halfWidth, caption.hourHand, caption.minuteHand)
        val centerX = CENTER + spot.x
        val titleY = CENTER + spot.y - 15f
        val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val shift = (ICON + ICON_GAP) / 2
        val titleX = if (rtl) centerX - shift else centerX + shift
        canvas.drawText(caption.title, titleX, titleY, text)
        val iconOffset = (text.measureText(caption.title) + ICON_GAP) / 2
        val iconLeft = (if (rtl) centerX + iconOffset - ICON / 2f else centerX - iconOffset - ICON / 2f).toInt()
        val iconTop = (titleY - 15f - ICON / 2f).toInt()
        context.getDrawable(caption.icon)!!.mutate().apply {
            setTint(palette.accent)
            setBounds(iconLeft, iconTop, iconLeft + ICON, iconTop + ICON)
            draw(canvas)
        }
        text.color = palette.accent
        text.textSize = 66f
        text.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText(caption.value, centerX, titleY + 64f, text)
        return bitmap
    }

    fun angle(time: ZonedDateTime) = (time.hour % 12) * 30f + time.minute / 2f

    private fun distance(a: Float, b: Float): Float {
        val (x1, y1) = point(a, RING_RADIUS)
        val (x2, y2) = point(b, RING_RADIUS)
        return hypot(x1 - x2, y1 - y2)
    }

    private fun point(angle: Float, radius: Float): Pair<Float, Float> {
        val radians = Math.toRadians(angle.toDouble())
        return CENTER + radius * sin(radians).toFloat() to CENTER - radius * cos(radians).toFloat()
    }
}

internal enum class Side { TOP, BOTTOM, RIGHT, LEFT }

internal data class Spot(val side: Side, val x: Float, val y: Float)

private const val CAPTION_HALF_HEIGHT = 52f
private const val CAPTION_EDGE = 232f
private const val HOUR_HAND = 154f
private const val MINUTE_HAND = 237f
private const val HAND_CLEARANCE = 13f

internal fun captionSpot(halfWidth: Float, hourHand: Float, minuteHand: Float?): Spot {
    val top = Spot(Side.TOP, 0f, -138.6f)
    val bottom = Spot(Side.BOTTOM, 0f, 123.8f)
    val vertical = if (hourHand in 90f..270f) listOf(top, bottom) else listOf(bottom, top)
    if (minuteHand == null) return vertical.first()
    val sideX = CAPTION_EDGE - halfWidth
    val spots = vertical + Spot(Side.RIGHT, sideX, 0f) + Spot(Side.LEFT, -sideX, 0f)
    fun clearance(spot: Spot) = min(
        handDistance(spot, halfWidth, hourHand, HOUR_HAND),
        listOf(0f, 3f, 6f).minOf { handDistance(spot, halfWidth, minuteHand + it, MINUTE_HAND) },
    )
    return spots.firstOrNull { clearance(it) >= HAND_CLEARANCE } ?: spots.maxBy(::clearance)
}

internal fun handDistance(spot: Spot, halfWidth: Float, angle: Float, length: Float): Float {
    val radians = Math.toRadians(angle.toDouble())
    return (0..40).minOf {
        val radius = length * it / 40
        val dx = abs(radius * sin(radians).toFloat() - spot.x) - halfWidth
        val dy = abs(-radius * cos(radians).toFloat() - spot.y) - CAPTION_HALF_HEIGHT
        hypot(max(dx, 0f), max(dy, 0f))
    }
}

internal fun spread(angles: List<Float>, spacing: Float): List<Float> {
    val result = angles.toFloatArray()
    val order = angles.indices.sortedBy { angles[it] }
    repeat(50) {
        for (i in order.indices) {
            val a = order[i]
            val b = order[(i + 1) % order.size]
            val gap = (result[b] - result[a] + 540f) % 360f - 180f
            if (abs(gap) < spacing) {
                val push = (spacing - gap) / 2
                result[a] -= push
                result[b] += push
            }
        }
    }
    return result.map { (it + 360f) % 360f }
}
