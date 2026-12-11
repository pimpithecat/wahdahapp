package world.taqwa.app.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.about.AboutLinks
import world.taqwa.app.crash.versionLabel
import world.taqwa.app.design.WahdahRadius
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.LocalTaqwaDark
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.WahdahSpace
import world.taqwa.app.design.components.CardDivider
import world.taqwa.app.design.components.TaqwaRow
import world.taqwa.app.design.components.drawExternalLink
import world.taqwa.app.i18n.uiLanguage
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.about_icon_open_website
import world.taqwa.app.resources.about_licence
import world.taqwa.app.resources.about_licence_value
import world.taqwa.app.resources.about_online_body
import world.taqwa.app.resources.about_online_title
import world.taqwa.app.resources.about_privacy_policy
import world.taqwa.app.resources.about_source
import world.taqwa.app.resources.about_source_value
import world.taqwa.app.resources.about_stays_body
import world.taqwa.app.resources.about_stays_title
import world.taqwa.app.resources.about_tagline
import world.taqwa.app.resources.about_website
import world.taqwa.app.resources.about_website_value
import world.taqwa.app.resources.settings_about
import world.taqwa.app.resources.wahdah_mark
import world.taqwa.app.resources.wahdah_mark_dark

/**
 * Settings › About Taqwa (privacy spec §6): who made this, what it promises, and where the
 * promise can be checked. Three cards in the settings idiom; the credits stay on their own
 * screen and are not repeated here.
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val colors = LocalTaqwaColors.current
    val uriHandler = LocalUriHandler.current
    val forward = LocalLayoutDirection.current == LayoutDirection.Ltr
    val website = AboutLinks.website(uiLanguage().code)
    val policy = AboutLinks.privacyPolicy(uiLanguage().code)
    // The version and build number Play shipped, not a hand-maintained string: a tester's report
    // then names the exact build even when two builds carry the same release name.
    val version = remember { versionLabel() }
    // A device with no browser fails silently rather than crashing (spec §6.3).
    fun open(url: String) {
        runCatching { uriHandler.openUri(url) }
    }

    SettingsScaffold(stringResource(Res.string.settings_about), onBack) {
        SettingsCard {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    // The product name, in Latin script in both locales, as on the icon.
                    Text("WahdahApp", style = TaqwaText.screenTitle, color = colors.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        version,
                        style = TaqwaText.caption,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(Res.string.about_tagline), style = TaqwaText.rowLabel, color = colors.textPrimary)
                }
                Spacer(Modifier.width(16.dp))
                // The icon is a shortcut to the site; the Website row below is the visible way in.
                AppIconTile(stringResource(Res.string.about_icon_open_website)) { open(website) }
            }
        }

        Spacer(Modifier.height(WahdahSpace.cardGap))
        SettingsCard {
            TaqwaRow(stringResource(Res.string.about_stays_title), subtitle = stringResource(Res.string.about_stays_body), verticalPadding = 4.dp)
            CardDivider()
            TaqwaRow(stringResource(Res.string.about_online_title), subtitle = stringResource(Res.string.about_online_body), verticalPadding = 4.dp)
        }
        Spacer(Modifier.height(WahdahSpace.cardGap))
        SettingsCard {
            // Two columns, two rows: the same four links in one card, without a 4-row list that
            // made About taller than the rest of Settings together.
            Column {
                Row(Modifier.fillMaxWidth()) {
                    LinkCell(stringResource(Res.string.about_website), forward, Modifier.weight(1f)) { open(website) }
                    Box(Modifier.width(1.dp).height(48.dp).background(LocalTaqwaColors.current.hairline))
                    LinkCell(stringResource(Res.string.about_privacy_policy), forward, Modifier.weight(1f)) { open(policy) }
                }
                CardDivider()
                Row(Modifier.fillMaxWidth()) {
                    LinkCell(stringResource(Res.string.about_source), forward, Modifier.weight(1f)) { open(AboutLinks.SOURCE) }
                    Box(Modifier.width(1.dp).height(48.dp).background(LocalTaqwaColors.current.hairline))
                    LinkCell(stringResource(Res.string.about_licence), forward, Modifier.weight(1f)) { open(AboutLinks.LICENCE) }
                }
            }
        }
    }
}

/** One compact half-width link in About's four-link card. */
@Composable
private fun LinkCell(label: String, forward: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalTaqwaColors.current
    Row(
        modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            // Compact grid: 15 sp keeps "Kode sumber"/"Source code" whole at a 1.3 system font
            // scale in a half-width cell; it still reads as the row label beside the other links.
            style = TaqwaText.rowLabel.copy(fontSize = 15.sp),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.size(16.dp)) { drawExternalLink(colors.textTertiary, forward) }
    }
}

/**
 * The Wahdah Islamiyah mark as it sits on the home screen: the design system's own `wahdah-mark`
 * art in light and `wahdah-mark-dark` in dark, on the card's surface inside a hairline rounded
 * tile. Tapping it opens the website: the clip comes before the click so the ripple keeps the
 * tile's corners, and the description names the destination for screen readers, since the tile
 * has no text of its own.
 */
@Composable
private fun AppIconTile(contentDescription: String, onClick: () -> Unit) {
    val colors = LocalTaqwaColors.current
    val dark = LocalTaqwaDark.current
    val shape = RoundedCornerShape(WahdahRadius.button)
    Box(
        Modifier
            .size(40.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.hairline, shape)
            .clickable(onClickLabel = contentDescription, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Image(
            painter = painterResource(if (dark) Res.drawable.wahdah_mark_dark else Res.drawable.wahdah_mark),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().padding(3.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

