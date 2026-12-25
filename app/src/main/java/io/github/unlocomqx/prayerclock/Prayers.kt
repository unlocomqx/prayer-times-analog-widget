package io.github.unlocomqx.prayerclock

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class Prayer(val label: String) {
    FAJR("Fajr"), DHUHR("Dhuhr"), ASR("Asr"), MAGHRIB("Maghrib"), ISHA("Isha")
}

enum class Method(val label: String, val parameters: () -> CalculationParameters) {
    MWL("Muslim World League", { CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters }),
    TUNISIA("Tunisia (18° / 18°)", { CalculationParameters(18.0, 18.0) }),
    EGYPT("Egyptian Authority", { CalculationMethod.EGYPTIAN.parameters }),
    UMM_AL_QURA("Umm al-Qura, Makkah", { CalculationMethod.UMM_AL_QURA.parameters }),
    KARACHI("Karachi", { CalculationMethod.KARACHI.parameters }),
    ISNA("North America (ISNA)", { CalculationMethod.NORTH_AMERICA.parameters }),
    DUBAI("Dubai", { CalculationMethod.DUBAI.parameters }),
    KUWAIT("Kuwait", { CalculationMethod.KUWAIT.parameters }),
    QATAR("Qatar", { CalculationMethod.QATAR.parameters }),
    SINGAPORE("Singapore", { CalculationMethod.SINGAPORE.parameters }),
    MOONSIGHTING("Moonsighting Committee", { CalculationMethod.MOON_SIGHTING_COMMITTEE.parameters });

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
