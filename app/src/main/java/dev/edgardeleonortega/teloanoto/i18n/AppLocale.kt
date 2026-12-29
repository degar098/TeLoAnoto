package dev.edgardeleonortega.teloanoto.i18n

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import java.util.Locale

/** [tag] null = follow the phone. */
enum class AppLanguage(val tag: String?, val nativeName: String) {
    SYSTEM(null, ""),
    SPANISH("es", "Español"),
    ENGLISH("en", "English"),
    GERMAN("de", "Deutsch"),
    FRENCH("fr", "Français"),
    ITALIAN("it", "Italiano"),
    CHINESE("zh-CN", "中文（简体）"),
    JAPANESE("ja", "日本語"),
}

/**
 * Language picked in Settings. Activities apply it in attachBaseContext, notifications and widgets
 * get their strings from [wrap].
 */
object AppLocale {
    private const val PREFS = "app_language"
    private const val KEY = "language"

    fun current(context: Context): AppLanguage {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return AppLanguage.entries.firstOrNull { it.name == name } ?: AppLanguage.SYSTEM
    }

    fun change(activity: Activity, language: AppLanguage) {
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language.name).commit()
        wrap(activity.applicationContext)
        activity.recreate()
    }

    /** Unchanged when following the phone. */
    fun wrap(base: Context): Context {
        val language = current(base)
        val locale = language.tag?.let(Locale::forLanguageTag) ?: systemLocale()
        // Dates and numbers follow it too.
        Locale.setDefault(locale)
        if (language == AppLanguage.SYSTEM) return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    private fun systemLocale(): Locale = Resources.getSystem().configuration.locales[0] ?: Locale.getDefault()
}
