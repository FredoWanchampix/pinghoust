package com.pinghoust.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Синхронизация языка между системными настройками приложения и настройками модуля.
 *
 * - На Android 13+ (API 33) используется системный per-app locale через
 *   android.app.LocaleManager: выбор в модуле пишется туда же, куда пишет
 *   системная страница «Язык приложения», поэтому оба места синхронизированы.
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

    /** Применить язык: системный per-app locale (33+) или конфигурация процесса. */
    fun apply(context: Context, language: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
            localeManager?.applicationLocales =
                if (language.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language)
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

    /**
     * Язык, выбранный в системных настройках приложения.
     * На старых версиях возвращает текущий язык системы.
     */
    fun systemPerAppLanguage(context: Context): String = current(context)
}
