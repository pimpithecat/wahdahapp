package world.taqwa.app.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object AppLocale {
    const val DEFAULT_LANGUAGE_TAG = "id"
    val defaultLocale: Locale = Locale.forLanguageTag(DEFAULT_LANGUAGE_TAG)

    /** The seven languages the app ships in, in both spellings Android uses for Indonesian. */
    private val supportedLanguages = setOf("en", "ar", "fr", "tr", "id", "in", "ur", "bn")

    /**
     * Indonesian is the fallback for a phone whose language the app does not ship, not an
     * override of one it does: an English, Arabic or Urdu phone keeps its own language.
     */
    fun configure(context: Context) {
        val system = systemLocale(context)
        if (system.language !in supportedLanguages) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val manager = context.getSystemService(LocaleManager::class.java)
                if (manager != null && manager.applicationLocales.isEmpty) {
                    manager.applicationLocales = LocaleList.forLanguageTags(DEFAULT_LANGUAGE_TAG)
                }
            } else {
                context.resources.updateConfiguration(
                    Configuration(context.resources.configuration).apply { setLocale(defaultLocale) },
                    context.resources.displayMetrics,
                )
            }
        }
        Locale.setDefault(selectedLocale(context))
    }

    fun wrap(base: Context): Context {
        val locale = selectedLocale(base)
        Locale.setDefault(locale)
        val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(configuration)
    }

    fun currentLocale(): Locale = Locale.getDefault()

    private fun systemLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (locales.isEmpty) Locale.getDefault() else locales[0]
    }

    private fun selectedLocale(context: Context): Locale {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
            if (locales != null && !locales.isEmpty) return locales[0]
        }
        val system = systemLocale(context)
        return if (system.language in supportedLanguages) system else defaultLocale
    }
}
