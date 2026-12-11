package world.taqwa.app.domain

import kotlin.time.Duration
import kotlin.time.Instant

enum class PrayerStatus { PASSED, CURRENT, UPCOMING }

/**
 * What a row is: an ordinary prayer row, or the derived Duha row. Duha is deliberately not a
 * [Prayer]: adding it there would leak into notifications, adhan planning and the widgets' five
 * obligatory starts. It borrows [Prayer.SUNRISE] as its identity only inside this row model.
 */
enum class TimelineRowKind { PRAYER, DUHA }

data class TimelineRow(
    val prayer: Prayer,
    val instant: Instant,
    val status: PrayerStatus,
    /** Friday's Dhuhr in the location's own zone; decided by `TimelineBuilder.isJumuah`. */
    val isJumuah: Boolean = false,
    /** [TimelineRowKind.DUHA] for the derived Duha row; everything else is [TimelineRowKind.PRAYER]. */
    val kind: TimelineRowKind = TimelineRowKind.PRAYER,
    /** False for a row a switch has put away; the row stays in the list so its reveal can animate. */
    val visible: Boolean = true,
)

data class TodayState(
    val rows: List<TimelineRow>,
    val next: PrayerTime,
    val countdown: Duration,
    val ringProgress: Float,
    /** A prayer that began in the last two seconds: the ring names it before the next interval. */
    val justArrived: PrayerTime? = null,
)
