package com.pinghoust.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Синхронизация языка между системными настройками приложения и настройками модуля.
 *
 * - На Android 13+ (API 33) используется системный per-app locale
 *   (AppCompatDelegate.setApplicationLocales): выбор в модуле пишется
 *   в системные настройки приложения, а выбор в системных настройках
 *   подхватывается при запуске и изменении конфигурации.
 * - На более старых версиях locale применяется к конфигурации приложения.
 */
object LocaleManager {

    /** Поддерживаемые языки: "" - как в системе. */
    val SUPPORTED = listOf("", "ru", "en")

    /** Текущий язык с учётом системного per-app locale. */
    fun current(context: Context): String {
        val locales: LocaleList = context.resources.configuration.locales
        val tag = if (locales.isEmpty) "" else locales[0].language
        return if (tag in SUPPORTED) tag else ""
    }

    /** Применить язык: в системный per-app locale (33+) и в текущий процесс. */
    fun apply(context: Context, language: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(language)
            )
        } else {
            val locale = if (language.isEmpty()) Locale.getDefault() else Locale(language)
            Locale.setDefault(locale)
            val config = Configuration(context.resources.configuration)
            config.setLocale(locale)
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
        }
    }

    /** Управляется ли язык системными настройками (для подсказки в интерфейсе). */
    fun isSystemManaged(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}
