package com.pinghoust

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

/**
 * Отдаёт конфигурацию и принимает статистику хуков от system_server.
 *
 * GET_CONFIG     -> список целей "<uid>:<hook1>,<hook2>"
 * GET_HOOK_STATS -> последние строки статистики "uid|hookId|STATUS|detail"
 * PUT_HOOK_STATS -> system_server присылает обновлённую статистику (Bundle "stats")
 */
class ConfigProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        return when (method) {
            METHOD_GET_CONFIG -> Bundle().apply {
                putStringArray(BUNDLE_TARGETS, com.pinghoust.data.SettingsBridge.readBlocking(ctx))
            }
            METHOD_GET_HOOK_STATS -> Bundle().apply {
                putStringArray(BUNDLE_STATS, StatsCache.read(ctx))
            }
            METHOD_PUT_HOOK_STATS -> {
                val lines = extras?.getStringArray(BUNDLE_STATS)
                if (lines != null) StatsCache.write(ctx, lines)
                Bundle.EMPTY
            }
            else -> null
        }
    }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?,
    ): Int = 0

    private companion object {
        const val METHOD_GET_CONFIG = "GET_CONFIG"
        const val METHOD_GET_HOOK_STATS = "GET_HOOK_STATS"
        const val METHOD_PUT_HOOK_STATS = "PUT_HOOK_STATS"
        const val BUNDLE_TARGETS = "targets"
        const val BUNDLE_STATS = "stats"
    }
}

/**
 * Последняя статистика хуков, присланная system_server.
 *
 * Хранится в SharedPreferences модуля: провайдер работает в процессе приложения,
 * а system_server передаёт данные по Binder.
 */
object StatsCache {

    private const val PREFS = "pinghoust_stats"
    private const val KEY = "stats"

    fun write(context: android.content.Context, lines: Array<String>) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY, LinkedHashSet(lines.toList()))
            .apply()
    }

    fun read(context: android.content.Context): Array<String> {
        val set = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet()) ?: emptySet()
        return set.toTypedArray()
    }
}
