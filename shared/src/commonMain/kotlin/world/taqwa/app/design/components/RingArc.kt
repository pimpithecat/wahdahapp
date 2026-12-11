package world.taqwa.app.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import world.taqwa.app.design.LocalTaqwaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The app's one ring: a hairline track with an accent arc filling clockwise from the top, drawn
 * by the Prayer screen's countdown and by the tasbeeh's counter so the two are the same object
 * seen twice. Extracted from [CountdownRing] when the tasbeeh needed the identical track, stroke
 * and cap — a second hand-drawn ring would have drifted from this one on the first tweak.
 *
 * [diameter] is the ring's own size; the stroke keeps its share of it (9 dp at 196 dp), so a
 * shrunken ring reads as the same ring rather than as a thicker one.
 *
 * The square is [requiredSize], not `size`: `size` is coerced by whatever the parent hands down,
 * so a caller whose column ran short of height — the tasbeeh held sideways did — measured the
 * ring at its full width and a third of its height and the circle came out an ellipse. A ring is
 * a circle or it is nothing, so this one refuses the parent's squeeze: it is always [diameter]
 * square, and a caller that cannot spare the room passes a smaller [diameter] instead.
 *
 * [ticks] are fractions of the whole ring, 0..1, at which a 1 dp mark in the *track* colour
 * crosses the stroke. Empty for a single-part counter and for the countdown. The mark is
 * invisible against the track it matches and appears only once the arc has swept past it, which
 * is exactly what it is for: on the post-prayer set the notches at 33 % and 66 % show which parts
 * are behind you without adding a colour the ring does not already have.
 */
@Composable
fun RingArc(
    progress: Float,
    diameter: Dp,
    modifier: Modifier = Modifier,
    ticks: List<Float> = emptyList(),
    /**
     * True for a countdown, whose arc is the time *left*: full just after a prayer and shrinking
     * to nothing at the next. False (the tasbeeh's counter) fills as the count moves forward.
     */
    remaining: Boolean = false,
) {
    val colors = LocalTaqwaColors.current
    // `drawArc` takes literal angles, so this is one of the few things in the app that does not
    // mirror itself with the layout direction. Time is read the way text is read: an Arabic
    // reader's clock hand sweeps from the top towards the left, so the arc fills anticlockwise.
    val sweepSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val sweepFraction = ringSweepFraction(progress, remaining)
    Canvas(modifier.requiredSize(diameter)) {
        val stroke = (diameter * (9f / 196f)).toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        // A 2.5 dp opening at twelve o'clock, plus the two round caps that reach half a stroke
        // past each end: the visible gap is the 2.5 dp, and the full ring still reads as a ring.
        val radius = (size.width - stroke) / 2f
        val gapDegrees = if (radius <= 0f) 0f else {
            ((2.5.dp.toPx() + stroke) / (PI.toFloat() * radius)) * 180f
        }
        val start = -90f + gapDegrees / 2f
        val fullSweep = 360f - gapDegrees
        // The dark theme's hairline is close to its background; lift the track so the empty part
        // of the ring is still a ring rather than a hole.
        val track = if (colors.background.luminance() < 0.5f) {
            colors.textTertiary.copy(alpha = 0.38f)
        } else {
            colors.hairline
        }
        drawArc(
            color = track,
            startAngle = start,
            sweepAngle = fullSweep,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = colors.ring,
            startAngle = start,
            sweepAngle = sweepSign * fullSweep * sweepFraction,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        if (ticks.isEmpty()) return@Canvas
        val centre = Offset(size.width / 2f, size.height / 2f)
        val tick = 1.dp.toPx()
        ticks.forEach { fraction ->
            // The same -90° origin and the same mirrored sweep as the arc, so a tick sits under
            // the point of the arc that reaches it in either direction.
            val degrees = -90f + sweepSign * 360f * fraction.coerceIn(0f, 1f)
            val radians = degrees * PI.toFloat() / 180f
            val unit = Offset(cos(radians), sin(radians))
            drawLine(
                color = colors.hairline,
                start = centre + unit * (radius - stroke / 2f),
                end = centre + unit * (radius + stroke / 2f),
                strokeWidth = tick,
                cap = StrokeCap.Butt,
            )
        }
    }
}

/** The arc's visible fraction: elapsed for a counter, remaining for the countdown. */
internal fun ringSweepFraction(progress: Float, remaining: Boolean): Float {
    val clamped = progress.coerceIn(0f, 1f)
    return if (remaining) 1f - clamped else clamped
}
