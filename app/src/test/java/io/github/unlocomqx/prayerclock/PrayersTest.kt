package io.github.unlocomqx.prayerclock

import java.time.LocalDate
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
}
