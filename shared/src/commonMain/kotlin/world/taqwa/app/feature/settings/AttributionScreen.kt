package world.taqwa.app.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.WahdahSpace
import world.taqwa.app.design.components.CardDivider
import world.taqwa.app.design.components.SettingsReveal
import world.taqwa.app.design.components.drawChevron
import world.taqwa.app.design.components.drawExternalLink
import world.taqwa.app.quran.TextKind
import world.taqwa.app.quran.TranslationInfo
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.attribution_group_quran
import world.taqwa.app.resources.attribution_group_reciters
import world.taqwa.app.resources.attribution_group_sources
import world.taqwa.app.resources.attribution_group_transliteration
import world.taqwa.app.resources.attribution_group_translations
import world.taqwa.app.resources.attribution_intro
import world.taqwa.app.resources.attribution_origin_body
import world.taqwa.app.resources.attribution_origin_title
import world.taqwa.app.resources.attribution_taqwa_body
import world.taqwa.app.resources.attribution_taqwa_title
import world.taqwa.app.resources.credit_adhkar
import world.taqwa.app.resources.credit_adhkar_detail
import world.taqwa.app.resources.credit_audio
import world.taqwa.app.resources.credit_audio_detail
import world.taqwa.app.resources.credit_chime
import world.taqwa.app.resources.credit_chime_detail
import world.taqwa.app.resources.credit_calculation
import world.taqwa.app.resources.credit_calculation_detail
import world.taqwa.app.resources.credit_cities
import world.taqwa.app.resources.credit_cities_detail
import world.taqwa.app.resources.credit_quran_font
import world.taqwa.app.resources.credit_quran_font_detail
import world.taqwa.app.resources.credit_quran_layout
import world.taqwa.app.resources.credit_quran_layout_detail
import world.taqwa.app.resources.credit_quran_text_layout
import world.taqwa.app.resources.credit_quran_text_layout_detail
import world.taqwa.app.resources.credit_khgt
import world.taqwa.app.resources.credit_khgt_detail
import world.taqwa.app.resources.credit_quran_text
import world.taqwa.app.i18n.uiLanguage
import world.taqwa.app.recitation.Reciter
import world.taqwa.app.resources.credit_quran_text_detail
import world.taqwa.app.resources.credit_recitations
import world.taqwa.app.resources.credit_recitations_detail
import world.taqwa.app.resources.credit_translations
import world.taqwa.app.resources.credit_translations_detail
import world.taqwa.app.resources.credit_typeface
import world.taqwa.app.resources.credit_typeface_detail
import world.taqwa.app.resources.quran_sheet_transliteration
import world.taqwa.app.resources.settings_attribution

private enum class CreditCategory { QURAN_TEXT, TRANSLATIONS, TRANSLITERATION, RECITERS, SOURCES }

private data class Credit(
    val what: String,
    val detail: String,
    val category: CreditCategory,
    /** Where the work comes from, shown bare; tapping the credit opens it (see [sourceUrl]). */
    val source: String? = null,
    /** A second paragraph under the detail, in the same tint: the ten reciters, named. */
    val extra: String? = null,
)

/** A source is shown bare ("tanzil.net"); the link it opens needs the scheme. */
internal fun sourceUrl(source: String): String = "https://$source"

/**
 * The contents of `docs/ATTRIBUTION.md`. GeoNames' CC BY 4.0 makes this screen an obligation.
 * The source lines stay literal: a domain name is the same in every language, and translating
 * one would break the very reference it exists to give.
 */
@Composable
private fun credits(translations: List<TranslationInfo>, reciters: List<Reciter>): List<Credit> = listOf(
    Credit(
        what = stringResource(Res.string.attribution_origin_title),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.attribution_origin_body),
        source = "salat.markazsunnah.com",
    ),
    Credit(
        what = stringResource(Res.string.attribution_taqwa_title),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.attribution_taqwa_body),
        source = "github.com/MohamedAbulgasem/Taqwa",
    ),
    Credit(
        what = stringResource(Res.string.credit_calculation),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.credit_calculation_detail),
        source = "github.com/batoulapps/adhan-kotlin",
    ),
    Credit(
        what = stringResource(Res.string.credit_cities),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.credit_cities_detail),
        source = "geonames.org",
    ),
    Credit(
        what = stringResource(Res.string.credit_typeface),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.credit_typeface_detail),
    ),
    Credit(
        what = stringResource(Res.string.credit_audio),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.credit_audio_detail),
    ),
    Credit(
        what = stringResource(Res.string.credit_chime),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.credit_chime_detail),
        source = "mixkit.co",
    ),
    Credit(
        what = stringResource(Res.string.credit_quran_text),
        category = CreditCategory.QURAN_TEXT,
        detail = stringResource(Res.string.credit_quran_text_detail),
        source = "tanzil.net",
    ),
    Credit(
        what = stringResource(Res.string.credit_quran_font),
        category = CreditCategory.QURAN_TEXT,
        detail = stringResource(Res.string.credit_quran_font_detail),
        source = "qurancomplex.gov.sa",
    ),
    Credit(
        what = stringResource(Res.string.credit_quran_layout),
        category = CreditCategory.QURAN_TEXT,
        detail = stringResource(Res.string.credit_quran_layout_detail),
        source = "files.quran.app",
    ),
    Credit(
        what = stringResource(Res.string.credit_khgt),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.credit_khgt_detail),
        source = "github.com/MTarjihPusat/khgt-hisabmu-js-html-api-300tahun",
    ),
    Credit(
        what = stringResource(Res.string.credit_quran_text_layout),
        category = CreditCategory.QURAN_TEXT,
        detail = stringResource(Res.string.credit_quran_text_layout_detail),
        source = "github.com/zonetecde/mushaf-layout",
    ),
    Credit(
        what = stringResource(Res.string.credit_translations),
        category = CreditCategory.TRANSLATIONS,
        detail = stringResource(Res.string.credit_translations_detail),
        source = "tanzil.net/trans",
    ),
    Credit(
        what = stringResource(Res.string.credit_recitations),
        category = CreditCategory.RECITERS,
        detail = stringResource(Res.string.credit_recitations_detail),
        source = "alquran.cloud",
        // Read from the catalogue in force, never written down here, for the same reason the
        // translations below are read from the database: a reciter withdrawn from the manifest
        // (spec §2's one obligation we can be held to) disappears from the app *and* from its
        // credits, with no app update and no line left behind naming someone we no longer carry.
        extra = uiLanguage().arabicScript.let { arabic ->
            reciters.joinToString(if (arabic) "، " else ", ") { if (arabic) it.nameAr else it.nameEn }
        }.takeIf { it.isNotBlank() },
    ),
    // The morning and evening adhkar (adhkar spec §4.2): Hisn al-Muslim through the OpenDua
    // dataset, whose CC BY 4.0 asks for exactly this — the collection, the dataset and its licence.
    Credit(
        what = stringResource(Res.string.credit_adhkar),
        category = CreditCategory.SOURCES,
        detail = stringResource(Res.string.credit_adhkar_detail),
        source = "opendua.org",
    ),
) + translations.map { translation ->
    // Read from the database, never hardcoded, so this list can never drift from what is
    // actually bundled (spec §6).
    // A translation's name is its own title in its own language and stays as stored; the
    // transliteration's stored name is the English word for what it is, so that one row takes the
    // localized label the reading sheet already uses instead.
    val what = if (translation.kind == TextKind.TRANSLITERATION) {
        stringResource(Res.string.quran_sheet_transliteration)
    } else {
        translation.name
    }
    Credit(
        what = what,
        detail = translation.translator,
        category = if (translation.kind == TextKind.TRANSLITERATION) {
            CreditCategory.TRANSLITERATION
        } else {
            CreditCategory.TRANSLATIONS
        },
    )
}

@Composable
fun AttributionScreen(
    translations: List<TranslationInfo>,
    reciters: List<Reciter>,
    onBack: () -> Unit,
) {
    val colors = LocalTaqwaColors.current
    val uriHandler = LocalUriHandler.current
    val forward = LocalLayoutDirection.current == LayoutDirection.Ltr
    val credits = credits(translations, reciters)
    // A device with no browser fails silently rather than crashing, as on the About screen.
    fun open(url: String) {
        runCatching { uriHandler.openUri(url) }
    }
    SettingsScaffold(stringResource(Res.string.settings_attribution), onBack) {
        Text(
            stringResource(Res.string.attribution_intro),
            style = TaqwaText.caption,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = SettingsGutter),
        )
        Spacer(Modifier.height(WahdahSpace.sectionGap))
        // The five categories share one card; each row is a 56 dp header, and its credits open
        // beneath it inside the same card without moving the header.
        SettingsCard {
            CreditCategory.entries.forEachIndexed { index, category ->
                val items = credits.filter { it.category == category }
                if (items.isEmpty()) return@forEachIndexed
                // Remembered across leaving the app for a source link and coming back.
                var expanded by rememberSaveable(category) { mutableStateOf(false) }
                if (index > 0) CardDivider()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable { expanded = !expanded }
                        .padding(start = 16.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        categoryLabel(category),
                        style = TaqwaText.rowLabel,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Canvas(
                        Modifier
                            .size(16.dp)
                            .rotate(if (expanded) (if (forward) 90f else -90f) else 0f),
                    ) { drawChevron(colors.textTertiary, forward) }
                }
                SettingsReveal(visible = expanded) {
                    Column {
                        items.forEachIndexed { creditIndex, credit ->
                            if (creditIndex > 0) CardDivider()
                            CreditRow(credit, ::open)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditRow(credit: Credit, open: (String) -> Unit) {
    val colors = LocalTaqwaColors.current
    val forward = LocalLayoutDirection.current == LayoutDirection.Ltr
    val source = credit.source
    val click = if (source != null) Modifier.clickable { open(sourceUrl(source)) } else Modifier
    Column(Modifier.fillMaxWidth().then(click).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(credit.what, style = TaqwaText.rowLabel, color = colors.textPrimary, modifier = Modifier.weight(1f))
            if (source != null) {
                Spacer(Modifier.width(12.dp))
                Canvas(Modifier.size(16.dp)) { drawExternalLink(colors.textTertiary, forward) }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(credit.detail, style = TaqwaText.caption, color = colors.textSecondary)
        if (credit.extra != null) {
            Spacer(Modifier.height(6.dp))
            Text(credit.extra, style = TaqwaText.caption, color = colors.textSecondary)
        }
        if (source != null) {
            Spacer(Modifier.height(2.dp))
            Text(source, style = TaqwaText.caption, color = colors.textTertiary)
        }
    }
}

@Composable
private fun categoryLabel(category: CreditCategory): String = stringResource(
    when (category) {
        CreditCategory.QURAN_TEXT -> Res.string.attribution_group_quran
        CreditCategory.TRANSLATIONS -> Res.string.attribution_group_translations
        CreditCategory.TRANSLITERATION -> Res.string.attribution_group_transliteration
        CreditCategory.RECITERS -> Res.string.attribution_group_reciters
        CreditCategory.SOURCES -> Res.string.attribution_group_sources
    },
)
