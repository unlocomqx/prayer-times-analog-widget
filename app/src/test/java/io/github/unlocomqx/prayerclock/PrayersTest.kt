package io.github.unlocomqx.prayerclock

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayersTest {
    private val zone = ZoneId.of("Asia/Riyadh")
    private val makkah = Settings(21.4225, 39.8262, Method.UMM_AL_QURA)
    private val date = LocalDate.of(2026, 1, 15)

    @Test
    fun prayersAreOrderedAndIshaFollowsMaghribBy90Minutes() {
        val times = prayersOn(date, makkah, zone)!!.map { it.time }
        assertEquals(times.sorted(), times)
        assertTrue(times.all { it.toLocalDate() == date })
        assertEquals(times[3].plusMinutes(90), times[4])
    }

    @Test
    fun nextPrayerCrossesMidnight() {
        val beforeMidnight = scheduleAt(date.atTime(23, 0).atZone(zone), makkah)!!
        assertEquals(Prayer.ISHA, beforeMidnight.current.prayer)
        assertEquals(Prayer.FAJR, beforeMidnight.next.prayer)
        assertEquals(date.plusDays(1), beforeMidnight.next.time.toLocalDate())

        val afterMidnight = scheduleAt(date.atTime(1, 0).atZone(zone), makkah)!!
        assertEquals(date.minusDays(1), afterMidnight.current.time.toLocalDate())
        assertEquals(date, afterMidnight.next.time.toLocalDate())
    }

    @Test
    fun prayerBecomesCurrentAtItsExactTime() {
        val dhuhr = prayersOn(date, makkah, zone)!![1]
        assertEquals(dhuhr, scheduleAt(dhuhr.time, makkah)!!.current)
    }

    @Test
    fun offsetsShiftOnlyTheirPrayer() {
        val base = prayersOn(date, makkah, zone)!!
        val shifted = prayersOn(date, makkah.copy(offsets = mapOf(Prayer.ASR to 5)), zone)!!
        assertEquals(base[2].time.plusMinutes(5), shifted[2].time)
        assertEquals(base[1], shifted[1])
    }

    @Test
    fun countsDownToPrayerAfterAdhanThenToNextAdhan() {
        val (_, dhuhr, asr) = prayersOn(date, makkah, zone)!!
        val waiting = scheduleAt(dhuhr.time, makkah)!!
        assertEquals(Event.PRAYER, waiting.event)
        assertEquals(PrayerAt(Prayer.DHUHR, dhuhr.time.plusMinutes(10)), waiting.target)

        val after = scheduleAt(dhuhr.time.plusMinutes(10), makkah)!!
        assertEquals(Event.ADHAN, after.event)
        assertEquals(asr, after.target)
    }

    @Test
    fun currentMarkerMovesToPrayerTimeUntilPrayer() {
        val today = prayersOn(date, makkah, zone)!!
        val dhuhr = today[1]
        val prayer = PrayerAt(Prayer.DHUHR, dhuhr.time.plusMinutes(10))
        assertEquals(today, scheduleAt(dhuhr.time.minusMinutes(1), makkah)!!.markers)
        assertEquals(today.map { if (it == dhuhr) prayer else it }, scheduleAt(dhuhr.time, makkah)!!.markers)
        assertEquals(today, scheduleAt(prayer.time, makkah)!!.markers)
    }

    @Test
    fun listKeepsAdhanTimesWhileWaitingForPrayer() {
        val today = prayersOn(date, makkah, zone)!!
        val waiting = scheduleAt(today[1].time, makkah)!!
        assertEquals(Event.PRAYER, waiting.event)
        assertEquals(today, waiting.adhans)
    }

    @Test
    fun defaultAndCustomDelays() {
        val times = prayersOn(date, makkah, zone)!!
        fun delays(settings: Settings) =
            times.map { Duration.between(it.time, prayerTime(it, settings)).toMinutes() }
        assertEquals(listOf(30L, 10L, 10L, 10L, 15L), delays(makkah))
        assertEquals(listOf(30L, 10L, 25L, 10L, 15L), delays(makkah.copy(delays = mapOf(Prayer.ASR to 25))))
    }

    @Test
    fun fixedTimeReplacesDelay() {
        val dhuhr = prayersOn(date, makkah, zone)!![1]
        val fixed = makkah.copy(fixedTimes = mapOf(Prayer.DHUHR to LocalTime.of(13, 0)))
        assertEquals(date.atTime(13, 0).atZone(zone), scheduleAt(dhuhr.time, fixed)!!.target.time)
    }

    @Test
    fun fixedTimeOutsideItsPrayerWindowIsSkipped() {
        val (_, dhuhr, asr) = prayersOn(date, makkah, zone)!!
        for (time in listOf(LocalTime.of(12, 0), LocalTime.of(17, 0))) {
            val fixed = makkah.copy(fixedTimes = mapOf(Prayer.DHUHR to time))
            assertEquals(asr, scheduleAt(dhuhr.time, fixed)!!.target)
        }
    }

    @Test
    fun fixedIshaAfterMidnightFallsOnNextDay() {
        val fixed = makkah.copy(fixedTimes = mapOf(Prayer.ISHA to LocalTime.of(0, 15)))
        val expected = date.plusDays(1).atTime(0, 15).atZone(zone)
        for (now in listOf(date.atTime(23, 0), date.plusDays(1).atTime(0, 5))) {
            val schedule = scheduleAt(now.atZone(zone), fixed)!!
            assertEquals(Event.PRAYER, schedule.event)
            assertEquals(expected, schedule.target.time)
        }
    }

    @Test
    fun crowdedBadgesSpreadApartAcrossTwelve() {
        val spread = spread(listOf(358f, 2f, 100f), 11.5f)
        assertEquals(354.25f, spread[0], 0.1f)
        assertEquals(5.75f, spread[1], 0.1f)
        assertEquals(100f, spread[2], 0.1f)
    }

    @Test
    fun remainingRoundsUpToWholeMinutes() {
        val prayer = date.atTime(18, 41).atZone(zone)
        assertEquals(17L, minutesRemaining(prayer.minusMinutes(17), prayer))
        assertEquals(17L, minutesRemaining(prayer.minusMinutes(17).plusSeconds(30), prayer))
        assertEquals(60L, minutesRemaining(prayer.minusMinutes(60), prayer))
        assertEquals(665L, minutesRemaining(prayer.minusMinutes(665), prayer))
    }

    @Test
    fun remainingTextIsHoursAndMinutes() {
        assertEquals("−4:53", remainingText(293))
        assertEquals("−1:00", remainingText(60))
        assertEquals("−0:05", remainingText(5))
    }

    @Test
    fun captionAvoidsTheHands() {
        for (halfWidth in listOf(70f, 85f)) for (time in 0 until 720) {
            val hour = time / 2f
            val minute = time % 60 * 6f
            val spot = captionSpot(halfWidth, hour, minute)
            assertTrue("$time", handDistance(spot, halfWidth, hour, 154f) >= 8f)
            assertTrue("$time", handDistance(spot, halfWidth, minute, 237f) >= 8f)
        }
    }

    @Test
    fun captionStaysPutWithoutMinuteHand() {
        assertEquals(Side.BOTTOM, captionSpot(85f, 0f, null).side)
        assertEquals(Side.TOP, captionSpot(85f, 180f, null).side)
    }
}
