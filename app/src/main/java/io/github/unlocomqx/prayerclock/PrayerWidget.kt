package io.github.unlocomqx.prayerclock

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.text.format.DateFormat
import android.util.SizeF
import android.widget.RemoteViews
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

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

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PrayerWidget::class.java)
            if (manager.getAppWidgetIds(component).isEmpty()) return

            val now = ZonedDateTime.now()
            val schedule = Store(context).settings()?.let { scheduleAt(now, it) }
            val dial = renderDial(context, schedule)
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
            scheduleRefresh(context, now, schedule)
        }

        fun renderDial(context: Context, schedule: Schedule?): Bitmap =
            DialRenderer.render(schedule) { it.format(timeFormat(context)) }

        fun views(context: Context, layout: Int, dial: Bitmap, schedule: Schedule?): RemoteViews {
            val format = timeFormat(context)
            val views = RemoteViews(context.packageName, layout)
            views.setImageViewBitmap(R.id.dial, dial)
            views.setContentDescription(
                android.R.id.background,
                schedule?.let { "Next prayer: ${it.next.prayer.label} at ${it.next.time.format(format)}" }
                    ?: "Prayer clock. Set your location.",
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
                val isNext = entry.prayer == schedule.next.prayer
                val shown = if (isNext) schedule.next else entry
                val item = RemoteViews(context.packageName, itemLayout)
                item.setTextViewText(R.id.name, shown.prayer.label)
                item.setTextViewText(R.id.time, shown.time.format(format))
                item.setTextColor(R.id.name, if (isNext) DialRenderer.GOLD else DialRenderer.MUTED)
                item.setTextColor(R.id.time, if (isNext) DialRenderer.GOLD else DialRenderer.IVORY)
                views.addView(R.id.list, item)
            }
            return views
        }

        private fun timeFormat(context: Context): DateTimeFormatter =
            DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm")

        private fun scheduleRefresh(context: Context, now: ZonedDateTime, schedule: Schedule?) {
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            val at = listOfNotNull(midnight, schedule?.next?.time).min()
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
