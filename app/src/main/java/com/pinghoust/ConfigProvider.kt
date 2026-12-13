package com.pinghoust

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.pinghoust.hooks.HookStats

/**
 * Отдаёт конфигурацию и статистику хуков.
 *
 * GET_CONFIG    -> список целей "<uid>:<hook1>,<hook2>"
 * GET_HOOK_STATS -> строки "uid|hookId|STATUS|detail" из system_server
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
                putStringArray(BUNDLE_STATS, HookStats.serialize())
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
        const val BUNDLE_TARGETS = "targets"
        const val BUNDLE_STATS = "stats"
    }
}
