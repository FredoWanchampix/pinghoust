package com.pinghoust

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

/**
 * Отдаёт конфигурацию процессу system_server.
 *
 * Данные читаются из DataStore через синхронный мост (SettingsBridge):
 * провайдер вызывается из system_server через Binder, поэтому чтение
 * должно быть блокирующим.
 */
class ConfigProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != METHOD_GET_CONFIG) return null
        val ctx = context ?: return null
        val bundle = Bundle()
        bundle.putStringArray(BUNDLE_TARGETS, com.pinghoust.data.SettingsBridge.readBlocking(ctx))
        return bundle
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
        const val BUNDLE_TARGETS = "targets"
    }
}
