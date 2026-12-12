package world.taqwa.app.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.contentWidth
import world.taqwa.app.nav.Tab
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.tab_prayer
import world.taqwa.app.resources.tab_quran
import world.taqwa.app.resources.tab_settings
import world.taqwa.app.resources.wahdah_tab_prayer

/**
 * [content] with the tab bar beneath it when [current] names a tab root, and [content] alone —
 * the whole screen — when it is null.
 *
 * The screens inside pad themselves for `safeDrawing`. Once the bar is there, the bar is the thing
 * sitting over the gesture area, so that inset is consumed here and the content is left padding
 * for the status bar only. Without this the two would both pad for it and leave a visible gap.
 *
 * Only the *bottom* is consumed. Held sideways the navigation bar and the camera cutout move to
 * the left and right edges, where this bar — which spans the foot of the screen — covers nothing
 * at all, so the screen above must still pad for them itself.
 *
 * The bar itself pads for [BarInsets] rather than `safeDrawing`, because safeDrawing also carries
 * the keyboard: the bar would climb to sit on top of it. The keyboard covering the bar, and the
 * list under it, is what a tab root has always done — which is also why the *whole* bottom of
 * safeDrawing is consumed for the content.
 */
@Composable
fun TaqwaTabScaffold(
    current: Tab?,
    onSelect: (Tab) -> Unit,
    /** A small dot on Settings while an app update is available and not yet acknowledged. */
    settingsBadge: Boolean = false,
    /**
     * An overlay pinned to the foot of the content, above the tab bar when there is one: the
     * recitation player bar (spec 3a §5.3). It sits here rather than in any screen because it has
     * to survive the walk from the surah list to the reader to the Mushaf, and because on a tab
     * root it belongs above the tab bar rather than over it.
     *
     * On a pushed screen (`current == null`) there is no tab bar, so the overlay is the
     * bottom-most thing on the screen and clears the gesture area itself; on a tab root this Box
     * has already consumed the bottom insets, so the same padding inside the bar comes to nothing
     * and the tab bar does the clearing.
     */
    bar: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    if (current == null) {
        Box(Modifier.fillMaxSize()) {
            content()
            Box(Modifier.align(Alignment.BottomCenter)) { bar() }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                // The whole bottom of safeDrawing, keyboard included: the bar covers the bottom
                // edge, and a tab root has always let the keyboard cover the bar and the list
                // under it rather than reflowing around it.
                .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        ) {
            content()
            Box(Modifier.align(Alignment.BottomCenter)) { bar() }
        }
        TaqwaTabBar(current, onSelect, settingsBadge = settingsBadge)
    }
}

/** What the bar and the space it occupies have to clear: the navigation bar, plus the camera
 * cutout, which sideways is a notch down one side rather than a band along the top. The design
 * system calls for `navigationBarsPadding`; the cutout joins it so the bar's items are reachable
 * on a landscape phone. Deliberately not `safeDrawing` — see [TaqwaTabScaffold]. */
private val BarInsets: WindowInsets
    @Composable get() = WindowInsets.navigationBars

/** The icon's 24 dp box (DESIGN.md §5). */
private val IconSize = 24.dp

/** The active tab's brandSoft pill: 48 x 28, radius 14, behind the icon only. */
private val PillWidth = 48.dp
private val PillHeight = 28.dp
private val PillRadius = 14.dp

/** Content height. The navigation-bar inset is added beneath it, never subtracted from it. */
private val BarHeight = 64.dp

/**
 * Prayer · Quran · Settings, as the design system draws them: a hairline top border, the page
 * background beneath it (not a raised surface — the bar is the page's own edge, not a card),
 * a 24 dp Material Symbols Rounded icon over a small semibold label, the active tab marked by a
 * brandSoft pill and the primary tint on both icon and label.
 *
 * Nothing mirrors by hand. The items sit in a `Row`, which resolves against
 * `LocalLayoutDirection`, so under Arabic they run from the right; a mosque, an open book and a
 * tune glyph are all symmetric enough to read the same in either direction.
 */
@Composable
fun TaqwaTabBar(
    current: Tab?,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
    settingsBadge: Boolean = false,
) {
    val colors = LocalTaqwaColors.current
    Column(modifier.fillMaxWidth().background(colors.background)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.hairline))
        Row(
            Modifier
                // Capped and centred like every screen's content: three items spread across a
                // 900 dp landscape screen would put Prayer and Settings a hand apart, with the
                // thumb able to reach neither.
                .contentWidth()
                // Outside the height, so the bar grows for the gesture bar rather than losing
                // its own 64 dp to it. Sideways it is the horizontal insets that matter — the
                // navigation bar is then at the ends of this row, not under it.
                .windowInsetsPadding(
                    BarInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .height(BarHeight)
                .selectableGroup(),
        ) {
            Tab.entries.forEach { tab ->
                TabItem(
                    tab,
                    selected = tab == current,
                    badge = settingsBadge && tab == Tab.SETTINGS,
                    onSelect = { onSelect(tab) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(tab: Tab, selected: Boolean, badge: Boolean, onSelect: () -> Unit) {
    val colors = LocalTaqwaColors.current
    val tint = if (selected) colors.primary else colors.textSecondary
    Column(
        // No ripple: a tab switch repaints the whole screen, which is feedback enough, and a
        // grey rectangle flashing across a third of the bar is louder than anything else here.
        Modifier.weight(1f).fillMaxHeight().selectable(
            selected = selected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Tab,
            onClick = onSelect,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(PillWidth, PillHeight)
                .then(
                    if (selected) {
                        Modifier
                            .clip(RoundedCornerShape(PillRadius))
                            .background(colors.primaryContainer)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when (tab) {
                // The Prayer tab is the Wahdah mark itself: the same minaret-and-globe silhouette
                // the notification uses, tinted with the tab's active/inactive colour.
                Tab.PRAYER -> Icon(
                    painter = painterResource(Res.drawable.wahdah_tab_prayer),
                    contentDescription = null,
                    modifier = Modifier.size(IconSize),
                    tint = tint,
                )
                Tab.QURAN -> Canvas(Modifier.size(IconSize)) {
                    drawMaterialSymbol(MaterialSymbols.MENU_BOOK, tint)
                }
                Tab.SETTINGS -> Canvas(Modifier.size(IconSize)) {
                    drawMaterialSymbol(MaterialSymbols.TUNE, tint)
                }
            }
            if (badge) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 1.dp, y = (-1).dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFC83400)),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(
                when (tab) {
                    Tab.PRAYER -> Res.string.tab_prayer
                    Tab.QURAN -> Res.string.tab_quran
                    Tab.SETTINGS -> Res.string.tab_settings
                },
            ),
            style = TaqwaText.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = tint,
        )
    }
}
