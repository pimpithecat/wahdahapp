package world.taqwa.app.design.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import world.taqwa.app.i18n.uiLanguage
import world.taqwa.app.i18n.uppercaseIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.TaqwaText

/** The ring's own diameter on a phone held upright — the size everything below is drawn against. */
val CountdownRingSize = 196.dp

@Composable
fun CountdownRing(
    progress: Float,
    label: String,
    countdown: String,
    clockTime: String,
    modifier: Modifier = Modifier,
    diameter: Dp = CountdownRingSize,
    /** One sentence for a screen reader in place of the three fragments inside; null leaves the texts as they are. */
    description: String? = null,
    /** Set for the two seconds after a prayer begins: the name, its zero countdown and its clock. */
    arrivedLabel: String? = null,
    arrivedCountdown: String? = null,
    arrivedClock: String? = null,
) {
    val colors = LocalTaqwaColors.current
    val reduceMotion = LocalReduceMotion.current
    // At a boundary the new interval's progress is ~0; for its first 300 ms the ring still shows
    // the old interval closing, then fills for the next one. Reduce motion skips both.
    val shownProgress by animateFloatAsState(
        targetValue = if (arrivedLabel != null) 1f else progress,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 300),
        label = "countdown-ring",
    )
    // [diameter] is only ever *smaller* than the default, when a sideways screen gives the ring
    // less than its own half-page to sit in; the stroke keeps its share of the diameter, so a
    // shrunken ring reads as the same ring rather than as a thicker one. The track, the arc and
    // its mirrored sweep live in [RingArc], which the tasbeeh's counter draws too.
    Box(
        modifier
            .size(diameter)
            .then(if (description == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = description }),
        contentAlignment = Alignment.Center,
    ) {
        RingArc(progress = shownProgress, diameter = diameter, remaining = true)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = (arrivedLabel ?: label).uppercaseIn(uiLanguage()),
                style = TaqwaText.sectionLabel.copy(fontSize = 11.sp),
                color = colors.accent,
                textAlign = TextAlign.Center,
            )
            // 36sp is the largest size at which the longest string a ring can show, "10:00:00" in
            // tabular Manrope Light, still clears the stroke on both sides (149dp inside 178dp);
            // scaled with the diameter so a landscape-shrunken ring keeps the same proportions.
            Text(
                text = if (arrivedLabel != null) arrivedCountdown.orEmpty() else countdown,
                style = TaqwaText.countdown.copy(fontSize = 36.sp * (diameter / CountdownRingSize)),
                color = colors.textPrimary,
            )
            Text(
                text = if (arrivedLabel != null) arrivedClock.orEmpty() else clockTime,
                style = TaqwaText.caption,
                color = colors.textSecondary,
            )
        }
    }
}
