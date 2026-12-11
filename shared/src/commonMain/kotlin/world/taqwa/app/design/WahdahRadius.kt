package world.taqwa.app.design

import androidx.compose.ui.unit.dp

/**
 * The app's corner radii, so a card is the same card on every screen. Chips, pills, segmented
 * controls and the drag handle keep their own full-round shapes and are not part of this scale.
 */
object WahdahRadius {
    /** Cards, search fields' surfaces and every grouped settings block. */
    val card = 16.dp

    /** Things inside a card or a page: rows, banners, search fields, thumbnails. */
    val inner = 12.dp

    /** Bottom sheets, top corners only. */
    val sheet = 24.dp

    /** Button-shaped surfaces and icon tiles. */
    val button = 14.dp
}
