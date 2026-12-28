package io.github.unlocomqx.prayerclock

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.text.format.DateFormat
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class Dials(val day: Bitmap, val night: Bitmap?)

class PrayerWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(refreshIntent(context))
    }

    companion object {
        private const val ACTION_REFRESH = "io.github.unlocomqx.prayerclock.REFRESH"

        fun refresh(base: Context) {
            val context = base.localized()
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PrayerWidget::class.java)
            if (manager.getAppWidgetIds(component).isEmpty()) return

            val now = ZonedDateTime.now()
            val store = Store(context)
            val schedule = store.settings()?.let { scheduleAt(now, it) }
            val dial = renderDial(context, schedule, now)
            manager.updateAppWidget(
                component,
                RemoteViews(
                    mapOf(
                        SizeF(100f, 100f) to views(context, R.layout.widget_dial, dial, schedule),
                        SizeF(200f, 260f) to views(context, R.layout.widget_tall, dial, schedule),
                        SizeF(270f, 110f) to views(context, R.layout.widget_wide, dial, schedule),
                    ),
                ),
            )
            scheduleRefresh(context, now, schedule, store.showNext && store.showRemaining)
        }

        fun renderDial(context: Context, schedule: Schedule?, now: ZonedDateTime): Dials {
            val store = Store(context)
            val caption = schedule?.target?.takeIf { store.showNext }?.let { (prayer, time) ->
                Caption(
                    schedule.event.icon,
                    context.getString(prayer.label),
                    if (store.showRemaining) remainingText(context, minutesRemaining(now, time))
                    else time.format(timeFormat(context)),
                    DialRenderer.angle(if (store.showRemaining) now else midpoint(schedule.current.time, time)),
                )
            }
            fun render(palette: Palette) =
                DialRenderer.render(context, palette, schedule, store.showNumbers, caption)
            val theme = store.theme
            return Dials(render(theme.day), if (theme.night == theme.day) null else render(theme.night))
        }

        private fun midpoint(from: ZonedDateTime, to: ZonedDateTime) =
            from.plus(Duration.between(from, to).dividedBy(2))

        private fun remainingText(context: Context, minutes: Long): String =
            if (minutes < 60) context.getString(R.string.remaining_minutes, minutes.toString())
            else context.getString(
                R.string.remaining_hours,
                (minutes / 60).toString(),
                (minutes % 60).toString().padStart(2, '0'),
            )

        fun views(context: Context, layout: Int, dials: Dials, schedule: Schedule?): RemoteViews {
            val (day, night) = Store(context).theme.let { it.day to it.night }
            val format = timeFormat(context)
            val views = RemoteViews(context.packageName, layout)
            views.setImageViewBitmap(R.id.dial, dials.day)
            views.setImageViewBitmap(R.id.dial_night, dials.night)
            val hasNight = dials.night != null
            views.setColorInt(R.id.dial, "setVisibility", View.VISIBLE, if (hasNight) View.GONE else View.VISIBLE)
            views.setColorInt(R.id.dial_night, "setVisibility", View.GONE, if (hasNight) View.VISIBLE else View.GONE)
            if (layout != R.layout.widget_dial) {
                views.setColorInt(android.R.id.background, "setBackgroundResource", day.panel, night.panel)
            }
            views.setIcon(
                R.id.clock, "setHourHand",
                Icon.createWithResource(context, day.hourHand), Icon.createWithResource(context, night.hourHand),
            )
            views.setIcon(
                R.id.clock, "setMinuteHand",
                Icon.createWithResource(context, day.minuteHand), Icon.createWithResource(context, night.minuteHand),
            )
            views.setIcon(
                R.id.clock,
                "setSecondHand",
                if (Store(context).showSeconds) Icon.createWithResource(context, R.drawable.hand_second) else null,
            )
            views.setInt(
                android.R.id.background, "setLayoutDirection", context.resources.configuration.layoutDirection,
            )
            views.setContentDescription(
                android.R.id.background,
                schedule?.target?.let { (prayer, time) ->
                    context.getString(
                        schedule.event.description, context.getString(prayer.label), time.format(format),
                    )
                } ?: context.getString(R.string.set_location),
            )
            views.setOnClickPendingIntent(
                android.R.id.background,
                PendingIntent.getActivity(
                    context, 0, Intent(context, SettingsActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            if (layout == R.layout.widget_dial) return views

            val itemLayout = if (layout == R.layout.widget_tall) R.layout.item_column else R.layout.item_row
            views.removeAllViews(R.id.list)
            schedule?.today?.forEach { entry ->
                val isTarget = entry.prayer == schedule.target.prayer
                val shown = if (entry.prayer == schedule.next.prayer) schedule.next else entry
                val item = RemoteViews(context.packageName, itemLayout)
                item.setTextViewText(R.id.name, context.getString(shown.prayer.label))
                item.setTextViewText(R.id.time, shown.time.format(format))
                item.setColorInt(
                    R.id.name, "setTextColor",
                    if (isTarget) day.accent else day.muted, if (isTarget) night.accent else night.muted,
                )
                item.setColorInt(
                    R.id.time, "setTextColor",
                    if (isTarget) day.accent else day.ink, if (isTarget) night.accent else night.ink,
                )
                views.addView(R.id.list, item)
            }
            return views
        }

        private fun timeFormat(context: Context): DateTimeFormatter =
            DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm")

        private fun scheduleRefresh(
            context: Context, now: ZonedDateTime, schedule: Schedule?, everyMinute: Boolean,
        ) {
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            val nextMinute = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            val at = listOfNotNull(
                midnight, schedule?.target?.time, nextMinute.takeIf { everyMinute && schedule != null },
            ).min()
            context.getSystemService(AlarmManager::class.java)
                .setExact(AlarmManager.RTC, at.toInstant().toEpochMilli(), refreshIntent(context))
        }

        private fun refreshIntent(context: Context) = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, PrayerWidget::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
