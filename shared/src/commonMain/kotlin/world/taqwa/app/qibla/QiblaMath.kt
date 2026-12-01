package world.taqwa.app.qibla

import world.taqwa.app.domain.GeoLocation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Everything decidable about pointing at the Kaaba, decided without a device. The bearing is the
 * standard great-circle initial bearing (spherical trigonometry, `atan2`); the distance is a
 * haversine.
 */
object QiblaMath {

    const val KAABA_LATITUDE = 21.4225
    const val KAABA_LONGITUDE = 39.8262
    private const val EARTH_RADIUS_KM = 6371.0

    /** Great-circle initial bearing to the Kaaba, degrees clockwise from true north. */
    fun bearing(from: GeoLocation): Double {
        fun rad(degrees: Double) = degrees * PI / 180.0
        val latP = rad(from.latitude)
        val latK = rad(KAABA_LATITUDE)
        val deltaLon = rad(KAABA_LONGITUDE - from.longitude)
        val y = sin(deltaLon) * cos(latK)
        val x = cos(latP) * sin(latK) - sin(latP) * cos(latK) * cos(deltaLon)
        return (atan2(y, x) * 180.0 / PI + 360.0) % 360.0
    }

    /** Haversine distance to the Kaaba, in kilometres. */
    fun distanceKm(from: GeoLocation): Double {
        fun rad(d: Double) = d * kotlin.math.PI / 180.0
        val dLat = rad(KAABA_LATITUDE - from.latitude)
        val dLon = rad(KAABA_LONGITUDE - from.longitude)
        val a = sin(dLat / 2).pow(2) +
            cos(rad(from.latitude)) * cos(rad(KAABA_LATITUDE)) * sin(dLon / 2).pow(2)
        return EARTH_RADIUS_KM * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    /**
     * Signed shortest angular distance from [a] to [b], in the range (-180, 180]. Positive
     * means [b] lies clockwise of [a]. This is the one piece of arithmetic that makes alignment
     * correct across the 0/360 seam — a naive subtraction reports 349 instead of 11.
     */
    fun angleDelta(a: Double, b: Double): Double {
        var delta = (b - a) % 360.0
        if (delta > 180.0) delta -= 360.0
        if (delta <= -180.0) delta += 360.0
        return delta
    }

    /** The spec's "aligned" (§4.3): a dial not yet aligned lights when the heading comes within
     * this many degrees of the bearing. */
    const val ALIGNED_ENTER_DEGREES = 5.0

    /**
     * An aligned dial goes out only when the heading is more than this many degrees off. The 2
     * degrees between this and [ALIGNED_ENTER_DEGREES] are hysteresis: a phone resting near the
     * 5-degree edge wanders across it with the sensor's noise, and with a single threshold the rim
     * flickered and the tick repeated on every crossing — about 43 ticks in 10 s, modelled, against
     * one with this gap.
     */
    const val ALIGNED_EXIT_DEGREES = 7.0

    /** True when [heading] is within [thresholdDegrees] of [bearing]: one threshold, no memory.
     * The spec's "aligned" (§4.3, amended 24 Oct 2026) is the three-argument call below, which
     * enters at [ALIGNED_ENTER_DEGREES] and leaves beyond [ALIGNED_EXIT_DEGREES]. */
    fun isAligned(heading: Double, bearing: Double, thresholdDegrees: Double = ALIGNED_ENTER_DEGREES): Boolean =
        abs(angleDelta(heading, bearing)) <= thresholdDegrees

    /**
     * The aligned decision with memory: entered within [ALIGNED_ENTER_DEGREES], left only beyond
     * [ALIGNED_EXIT_DEGREES], [wasAligned] being the previous reading's answer. This is the rule
     * the phone's view model and the Watch dial share, for the lit rim and the tick alike, so it
     * lives here, pure and platform-free, rather than in either of them.
     */
    fun isAligned(heading: Double, bearing: Double, wasAligned: Boolean): Boolean =
        isAligned(heading, bearing, if (wasAligned) ALIGNED_EXIT_DEGREES else ALIGNED_ENTER_DEGREES)
}
