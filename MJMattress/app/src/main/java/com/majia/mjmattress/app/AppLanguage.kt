package com.majia.mjmattress.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.annotation.StringRes
import com.majia.mjmattress.R
import java.util.Locale

object AppLanguage {
    enum class Option(
        val tag: String,
        val nativeName: String,
        @StringRes val labelRes: Int,
    ) {
        ZH("zh-CN", "简体中文", R.string.language_zh),
        EN("en", "English", R.string.language_en),
        RU("ru", "Русский", R.string.language_ru),
        JA("ja", "日本語", R.string.language_ja),
        ES("es", "Español", R.string.language_es),
    }

    fun current(context: Context): Option? {
        val saved = savedTag(context)
        if (saved != null) return fromTag(saved)
        return match(context.resources.configuration.locales[0])
    }

    internal fun optionForTag(tag: String): Option? = fromTag(tag)

    fun select(context: Context, option: Option) {
        val prefs = prefs(context)
        val saved = prefs.getString(AppSetting.appLanguage, null)
        if (saved == option.tag) return
        if (saved.isNullOrBlank() && current(context) == option) {
            prefs.edit().putString(AppSetting.appLanguage, option.tag).commit()
            return
        }
        prefs.edit().putString(AppSetting.appLanguage, option.tag).commit()
        context.findActivity()?.recreate()
    }

    fun wrap(context: Context): Context {
        val tag = savedTag(context) ?: return context
        val locale = localeOf(tag)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }

    private fun savedTag(context: Context): String? {
        return prefs(context).getString(AppSetting.appLanguage, null)?.takeIf { it.isNotBlank() }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)

    private fun fromTag(tag: String): Option? {
        val normalized = tag.lowercase(Locale.US)
        return when {
            normalized == "en" || normalized.startsWith("en-") -> Option.EN
            normalized == "ru" || normalized.startsWith("ru-") -> Option.RU
            normalized == "ja" || normalized.startsWith("ja-") -> Option.JA
            normalized == "es" || normalized.startsWith("es-") -> Option.ES
            normalized == "zh" || normalized.startsWith("zh-") -> Option.ZH
            else -> null
        }
    }

    private fun match(locale: Locale): Option? = fromTag(locale.toLanguageTag())

    private fun localeOf(tag: String): Locale = when (fromTag(tag)) {
        Option.ZH -> Locale.SIMPLIFIED_CHINESE
        Option.EN -> Locale.ENGLISH
        Option.RU -> Locale("ru")
        Option.JA -> Locale.JAPANESE
        Option.ES -> Locale("es")
        null -> Locale.forLanguageTag(tag)
    }

    private fun Context.findActivity(): Activity? {
        var current: Context = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
