package world.taqwa.app.prayer

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.number
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toInstant
import world.taqwa.app.domain.Prayer
import world.taqwa.app.prayer.engine.day.PrayerDay
import world.taqwa.app.prayer.engine.method.AsrSchool
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.tan
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class WebCalculationSettings(
    val fajrAngle: Double = 17.5,
    val ishaAngle: Double = 18.0,
    val mazhab: String = "syafii",
    val ihtiyatFajr: Int = 0,
    val ihtiyatDhuhr: Int = 4,
    val ihtiyatAsr: Int = 0,
    val ihtiyatMaghrib: Int = 2,
    val ihtiyatIsha: Int = 0,
)

data class WebPrayerTimes(
    val fajr: Instant,
    val sunrise: Instant,
    val dhuhr: Instant,
    val asr: Instant,
    val maghrib: Instant,
    val isha: Instant,
    val imsak: Instant,
    val duha: Instant,
)

object WebPrayerCalculator {
    private const val DEGREES_TO_RADIANS = PI / 180.0
    private const val RADIANS_TO_DEGREES = 180.0 / PI
    private const val J2000 = 2_451_545.0

    val Default = WebCalculationSettings()

    fun calculate(
        latitude: Double,
        longitude: Double,
        date: LocalDate,
        zone: TimeZone,
        settings: WebCalculationSettings = Default,
    ): WebPrayerTimes {
        val julianDay = julianDay(date)
        val t = (julianDay - J2000) / 36_525.0
        val declination = solarDeclination(t)
        val equationOfTime = equationOfTime(t)

        val latitudeRad = latitude * DEGREES_TO_RADIANS
        val declinationRad = declination * DEGREES_TO_RADIANS
        val transit = 12.0 - longitude / 15.0 - equationOfTime / 60.0
        val sunriseAngle = -0.833
        val fajrAngle = -settings.fajrAngle
        val ishaAngle = -settings.ishaAngle

        val sunriseUtc = prayerTime(latitudeRad, declinationRad, sunriseAngle, transit, afternoon = false)
        val sunsetUtc = prayerTime(latitudeRad, declinationRad, sunriseAngle, transit, afternoon = true)
        val fajrUtc = prayerTime(latitudeRad, declinationRad, fajrAngle, transit, afternoon = false)
        val ishaUtc = prayerTime(latitudeRad, declinationRad, ishaAngle, transit, afternoon = true)
        val asrUtc = asrTime(latitudeRad, declinationRad, transit, settings.mazhab)

        val offset = timezoneOffsetHours(zone, date)

        fun rounded(timeUtc: Double, ihtiyat: Int): Instant =
            instantOf(date, zone, roundUpToMinute(timeToWallSeconds(timeUtc + offset), ihtiyat))

        val fajr = rounded(fajrUtc, settings.ihtiyatFajr)
        val sunrise = rounded(sunriseUtc, 0)
        val dhuhr = rounded(transit, settings.ihtiyatDhuhr)
        val asr = rounded(asrUtc, settings.ihtiyatAsr)
        val maghrib = rounded(sunsetUtc, settings.ihtiyatMaghrib)
        val isha = rounded(ishaUtc, settings.ihtiyatIsha)

        return WebPrayerTimes(
            fajr = fajr,
            sunrise = sunrise,
            dhuhr = dhuhr,
            asr = asr,
            maghrib = maghrib,
            isha = isha,
            imsak = fajr - 10.minutes,
            duha = sunrise + 15.minutes,
        )
    }

    fun prayerDay(
        latitude: Double,
        longitude: Double,
        date: LocalDate,
        zone: TimeZone,
        settings: WebCalculationSettings = Default,
        school: AsrSchool = AsrSchool.STANDARD,
        methodId: String = "web",
    ): PrayerDay {
        val times = calculate(latitude, longitude, date, zone, settings)
        val other = calculateAsrOther(latitude, longitude, date, zone, settings.mazhab)
        val ends = buildMap {
            put(Prayer.FAJR, times.sunrise)
            put(Prayer.DHUHR, if (school == AsrSchool.STANDARD) times.asr else other)
            put(Prayer.ASR, times.maghrib)
            put(Prayer.MAGHRIB, times.isha)
        }
        return PrayerDay(
            date = date,
            fajr = times.fajr,
            sunrise = times.sunrise,
            dhuhr = times.dhuhr,
            asr = times.asr,
            asrOther = other,
            maghrib = times.maghrib,
            isha = times.isha,
            sunset = times.maghrib,
            endOfEating = times.imsak,
            imsak = times.imsak,
            ends = ends,
            methodId = methodId,
        )
    }

    private fun calculateAsrOther(latitude: Double, longitude: Double, date: LocalDate, zone: TimeZone, mazhab: String): Instant {
        val julianDay = julianDay(date)
        val t = (julianDay - J2000) / 36_525.0
        val declination = solarDeclination(t)
        val equationOfTime = equationOfTime(t)
        val transit = 12.0 - longitude / 15.0 - equationOfTime / 60.0
        val otherMazhab = if (mazhab == "hanafi") "syafii" else "hanafi"
        val offset = timezoneOffsetHours(zone, date)
        val asrUtc = asrTime(latitude * DEGREES_TO_RADIANS, declination * DEGREES_TO_RADIANS, transit, otherMazhab)
        return instantOf(date, zone, roundUpToMinute(timeToWallSeconds(asrUtc + offset), 0))
    }

    private fun julianDay(date: LocalDate): Double {
        val year = date.year
        val month = date.month.number
        val day = date.day
        val a = floor((14 - month) / 12.0).toInt()
        val y = year - a
        val m = month + 12 * a - 3
        return day + floor((153 * m + 2) / 5.0) + 365 * y +
            floor(y / 4.0) - floor(y / 100.0) + floor(y / 400.0) + 1_721_119
    }

    private fun solarDeclination(t: Double): Double {
        val l0 = 280.46646 + t * (36_000.76983 + t * 0.0003032)
        val m = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        val c = (1.914602 - t * (0.004817 + 0.000014 * t)) * sin(m * DEGREES_TO_RADIANS) +
            (0.019993 - 0.000101 * t) * sin(2 * m * DEGREES_TO_RADIANS) +
            0.000289 * sin(3 * m * DEGREES_TO_RADIANS)
        val trueLong = (l0 + c) % 360.0
        val eclipticLongRad = trueLong * DEGREES_TO_RADIANS
        val obliquity = 23.4392911 - 0.0130042 * t - 0.00000016 * t * t + 0.000000504 * t * t * t
        return asin(sin(obliquity * DEGREES_TO_RADIANS) * sin(eclipticLongRad)) * RADIANS_TO_DEGREES
    }

    private fun equationOfTime(t: Double): Double {
        val l0 = 280.46646 + t * (36_000.76983 + t * 0.0003032)
        val m = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        val obliquity = 23.4392911 - 0.0130042 * t - 0.00000016 * t * t + 0.000000504 * t * t * t
        val l0Rad = l0 * DEGREES_TO_RADIANS
        val mRad = m * DEGREES_TO_RADIANS
        val y = tan((obliquity / 2) * DEGREES_TO_RADIANS).let { it * it }
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val eot = y * sin(2 * l0Rad) -
            2 * e * sin(mRad) +
            4 * e * y * sin(mRad) * cos(2 * l0Rad) -
            0.5 * y * y * sin(4 * l0Rad) -
            1.25 * e * e * sin(2 * mRad)
        return eot * RADIANS_TO_DEGREES * 4
    }

    private fun prayerTime(
        latitudeRad: Double,
        declinationRad: Double,
        angle: Double,
        transit: Double,
        afternoon: Boolean,
    ): Double {
        val angleRad = angle * DEGREES_TO_RADIANS
        val cosHourAngle = (sin(angleRad) - sin(latitudeRad) * sin(declinationRad)) /
            (cos(latitudeRad) * cos(declinationRad))
        if (abs(cosHourAngle) > 1.0) return if (afternoon) transit + 1.5 else transit - 1.5
        val hourAngle = acos(cosHourAngle) * RADIANS_TO_DEGREES / 15.0
        return if (afternoon) transit + hourAngle else transit - hourAngle
    }

    private fun asrTime(
        latitudeRad: Double,
        declinationRad: Double,
        transit: Double,
        mazhab: String,
    ): Double {
        val shadowFactor = if (mazhab == "hanafi") 2.0 else 1.0
        val altitude = atan(1.0 / (shadowFactor + tan(abs(latitudeRad - declinationRad))))
        val cosHourAngle = (sin(altitude) - sin(latitudeRad) * sin(declinationRad)) /
            (cos(latitudeRad) * cos(declinationRad))
        if (abs(cosHourAngle) > 1.0) return transit + 3.0
        val hourAngle = acos(cosHourAngle) * RADIANS_TO_DEGREES / 15.0
        return transit + hourAngle
    }

    private fun timezoneOffsetHours(zone: TimeZone, date: LocalDate): Int {
        val seconds = zone.offsetAt(date.atTime(LocalTime(12, 0)).toInstant(zone)).totalSeconds
        return floor(seconds / 3600.0 + 0.5).toInt()
    }

    private fun timeToWallSeconds(timeDecimal: Double): Long {
        var normalized = timeDecimal
        while (normalized < 0.0) normalized += 24.0
        while (normalized >= 24.0) normalized -= 24.0
        val hours = floor(normalized).toInt()
        val minutesDecimal = (normalized - hours) * 60.0
        val minutes = floor(minutesDecimal).toInt()
        val seconds = round((minutesDecimal - minutes) * 60.0).toInt()
        return hours * 3600L + minutes * 60L + seconds
    }

    private fun roundUpToMinute(wallSeconds: Long, ihtiyatMinutes: Int): Long {
        val total = wallSeconds + ihtiyatMinutes * 60L
        val floorMinute = total.floorDiv(60L)
        return if (floorMinute * 60L == total) total else (floorMinute + 1L) * 60L
    }

    private fun instantOf(date: LocalDate, zone: TimeZone, wallSeconds: Long): Instant =
        Instant.fromEpochSeconds(date.atStartOfDayIn(zone).epochSeconds + wallSeconds)
}
