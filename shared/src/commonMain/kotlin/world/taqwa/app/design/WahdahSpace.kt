package world.taqwa.app.design

import androidx.compose.ui.unit.dp

/**
 * The design system's spacing scale, in one place so screens cannot drift a dp at a time:
 * a 16 dp page gutter, 12 dp between cards, 16 dp between sections, 14 dp inside a card, and
 * 16 dp between a pushed screen's 56 dp bar and its first content.
 */
object WahdahSpace {
    val gutter = 16.dp
    val cardGap = 12.dp
    val sectionGap = 16.dp
    val cardPad = 14.dp
    val barGap = 16.dp
}
