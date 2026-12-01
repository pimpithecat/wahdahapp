package world.taqwa.app.mushaf

import androidx.compose.ui.geometry.Rect
import world.taqwa.app.feature.quran.AyahLineBounds
import world.taqwa.app.feature.quran.PageAyahInfo
import kotlin.math.max
import kotlin.math.min

/** One row of `glyphs`, in the page image's own pixel coordinates. */
data class GlyphRow(
    val line: Int,
    val surah: Int,
    val ayah: Int,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
)

/**
 * Groups glyph rows into the one rectangle per ayah per line that the renderer highlights. This
 * is the same shape quran.com's page data exposes: an ayah that runs across five lines has five
 * rectangles, and the union of all of them is the page-wide ayah extent.
 */
fun pageAyahInfo(page: Int, rows: List<GlyphRow>): PageAyahInfo {
    val byAyah = linkedMapOf<Pair<Int, Int>, MutableMap<Int, Rect>>()
    var pageBounds: Rect? = null
    for (row in rows) {
        val rect = Rect(row.minX, row.minY, row.maxX, row.maxY)
        val key = row.surah to row.ayah
        val lines = byAyah.getOrPut(key) { linkedMapOf() }
        lines[row.line] = lines[row.line]?.let { union(it, rect) } ?: rect
        pageBounds = pageBounds?.let { union(it, rect) } ?: rect
    }
    val ayahBounds = byAyah.mapValues { (_, lines) ->
        lines.entries.sortedBy { it.key }.map { AyahLineBounds(it.key, it.value) }
    }
    return PageAyahInfo(page, pageBounds ?: Rect.Zero, ayahBounds)
}

internal fun union(a: Rect, b: Rect): Rect = Rect(
    left = min(a.left, b.left),
    top = min(a.top, b.top),
    right = max(a.right, b.right),
    bottom = max(a.bottom, b.bottom),
)
