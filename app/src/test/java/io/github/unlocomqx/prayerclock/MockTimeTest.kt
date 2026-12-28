package io.github.unlocomqx.prayerclock

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MockTimeTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val store = Store(context)
    private val zone = ZoneId.of("Africa/Tunis")
    private val date = LocalDate.of(2026, 12, 28)

    @Before
    fun setUp() {
        store.setLocation(36.8, 10.18)
        store.setMethod(Method.TUNISIA)
        store.setFixedTime(Prayer.DHUHR, LocalTime.of(13, 0))
    }

    private fun addWidget() {
        val manager = AppWidgetManager.getInstance(context)
        val id = shadowOf(manager).createWidget(PrayerWidget::class.java, R.layout.widget_tall)
        shadowOf(manager).setAllowedToBindAppWidgets(true)
        manager.bindAppWidgetIdIfAllowed(id, ComponentName(context, PrayerWidget::class.java))
    }

    private fun at(time: String) = date.atTime(LocalTime.parse(time)).atZone(zone)

    @Test
    fun alarmsWakeTheWidgetAtEveryAdhanAndPrayer() {
        store.setShowRemaining(false)
        addWidget()
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        val adhans = prayersOn(date, store.settings()!!, zone)!!
        val expected = adhans.flatMap { listOf(it.time, prayerTime(it, store.settings()!!)) } +
            date.plusDays(1).atStartOfDay(zone)

        var now: ZonedDateTime = date.atStartOfDay(zone)
        val woken = expected.map {
            PrayerWidget.refresh(context, now)
            now = Instant.ofEpochMilli(alarms.scheduledAlarms.single().triggerAtMs).atZone(zone)
            now
        }
        assertEquals(expected, woken)
    }

    @Test
    fun countdownRefreshesEveryMinute() {
        store.setShowRemaining(true)
        addWidget()
        PrayerWidget.refresh(context, at("12:40").plusSeconds(20))
        val alarm = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.single()
        assertEquals(at("12:41").toInstant().toEpochMilli(), alarm.triggerAtMs)
    }

    @Test
    fun rendersWidgetAroundDhuhr() {
        store.setShowRemaining(true)
        val directory = File("build/mock-time").apply { mkdirs() }
        for (language in listOf(Store.ENGLISH, Store.ARABIC)) for (theme in listOf(Theme.LIGHT, Theme.DARK)) {
            store.setLanguage(language)
            store.setTheme(theme)
            for (time in listOf("12:10", "12:30", "12:59", "13:00")) {
                val image = snapshot(at(time))
                File(directory, "$language-${theme.name.lowercase()}-${time.replace(":", "")}.png")
                    .outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    private fun snapshot(now: ZonedDateTime): Bitmap {
        val localized = context.localized()
        val schedule = scheduleAt(now, store.settings()!!)!!
        val dial = PrayerWidget.renderDial(localized, schedule, now)
        val parent = FrameLayout(localized)
        val view = PrayerWidget.views(localized, R.layout.widget_tall, dial, schedule).apply(localized, parent)
        view.findViewById<View>(R.id.clock).visibility = View.INVISIBLE
        view.measure(
            MeasureSpec.makeMeasureSpec(560, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(680, MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 560, 680)
        return Bitmap.createBitmap(560, 680, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }
}
