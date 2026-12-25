package io.github.unlocomqx.prayerclock

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class Prayer(val label: Int, val badge: Int) {
    FAJR(R.string.fajr, R.string.fajr_badge),
    DHUHR(R.string.dhuhr, R.string.dhuhr_badge),
    ASR(R.string.asr, R.string.asr_badge),
    MAGHRIB(R.string.maghrib, R.string.maghrib_badge),
    ISHA(R.string.isha, R.string.isha_badge),
}

enum class Method(val label: Int, val parameters: () -> CalculationParameters) {
    MWL(R.string.method_mwl, { CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters }),
    TUNISIA(R.string.method_tunisia, { CalculationParameters(18.0, 18.0) }),
    EGYPT(R.string.method_egypt, { CalculationMethod.EGYPTIAN.parameters }),
    UMM_AL_QURA(R.string.method_umm_al_qura, { CalculationMethod.UMM_AL_QURA.parameters }),
    KARACHI(R.string.method_karachi, { CalculationMethod.KARACHI.parameters }),
    ISNA(R.string.method_isna, { CalculationMethod.NORTH_AMERICA.parameters }),
    DUBAI(R.string.method_dubai, { CalculationMethod.DUBAI.parameters }),
    KUWAIT(R.string.method_kuwait, { CalculationMethod.KUWAIT.parameters }),
    QATAR(R.string.method_qatar, { CalculationMethod.QATAR.parameters }),
    SINGAPORE(R.string.method_singapore, { CalculationMethod.SINGAPORE.parameters }),
    MOONSIGHTING(R.string.method_moonsighting, { CalculationMethod.MOON_SIGHTING_COMMITTEE.parameters });

    companion object {
        fun forZone(zone: ZoneId) = if (zone.id == "Africa/Tunis") TUNISIA else MWL
    }
}

data class Settings(
    val latitude: Double,
    val longitude: Double,
    val method: Method,
    val hanafiAsr: Boolean = false,
    val offsets: Map<Prayer, Int> = emptyMap(),
)

data class PrayerAt(val prayer: Prayer, val time: ZonedDateTime)

data class Schedule(val today: List<PrayerAt>, val current: PrayerAt, val next: PrayerAt)

fun prayersOn(date: LocalDate, settings: Settings, zone: ZoneId): List<PrayerAt>? {
    val parameters = settings.method.parameters()
    parameters.madhab = if (settings.hanafiAsr) Madhab.HANAFI else Madhab.SHAFI
    val times = PrayerTimes(
        Coordinates(settings.latitude, settings.longitude),
        DateComponents(date.year, date.monthValue, date.dayOfMonth),
        parameters,
    )
    return listOf(
        Prayer.FAJR to times.fajr,
        Prayer.DHUHR to times.dhuhr,
        Prayer.ASR to times.asr,
        Prayer.MAGHRIB to times.maghrib,
        Prayer.ISHA to times.isha,
    ).map { (prayer, instant) ->
        if (instant == null) return null
        val offset = (settings.offsets[prayer] ?: 0).toLong()
        PrayerAt(prayer, Instant.ofEpochMilli(instant.time).atZone(zone).truncatedTo(ChronoUnit.MINUTES).plusMinutes(offset))
    }
}

fun scheduleAt(now: ZonedDateTime, settings: Settings): Schedule? {
    val date = now.toLocalDate()
    val today = prayersOn(date, settings, now.zone) ?: return null
    val yesterday = prayersOn(date.minusDays(1), settings, now.zone) ?: return null
    val tomorrow = prayersOn(date.plusDays(1), settings, now.zone) ?: return null
    val all = yesterday + today + tomorrow
    val next = all.firstOrNull { it.time > now } ?: return null
    val current = all.lastOrNull { it.time <= now } ?: return null
    return Schedule(today, current, next)
}

fun minutesRemaining(now: ZonedDateTime, until: ZonedDateTime): Long =
    (Duration.between(now, until).toMillis() + 59_999) / 60_000
