package com.pinghoust

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.util.Log

/**
 * Отдаёт конфигурацию и принимает данные от system_server.
 *
 * GET_CONFIG       -> список целей "<uid>:<hook1>,<hook2>"
 * GET_HOOK_STATS   -> последние строки статистики "uid|hookId|STATUS|detail"
 * PUT_HOOK_STATS   -> system_server присылает обновлённую статистику (Bundle "stats")
 * GET_MODULE_STATE -> состояние загруженного в system_server модуля
 * PUT_MODULE_STATE -> system_server сообщает, что загрузился и поставил хуки
 */
class ConfigProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        // Проверка вызывающего: провайдер exported, но обслуживает только
        // system_server (uid 1000), root (0) и сам модуль. Иначе любое
        // приложение могло бы прочитать цели или подделать статистику.
        val caller = android.os.Binder.getCallingUid()
        // Приложение-цель НЕ имеет доступа к настройкам модуля: хуки для него
        // работают без чтения конфига.
        val allowed = caller == android.os.Process.SYSTEM_UID ||
            caller == 0 ||
            caller == android.os.Process.myUid()
        if (!allowed) {
            android.util.Log.w("PinGhost", "ConfigProvider: отклонён вызов $method от uid $caller")
            return null
        }
        return when (method) {
            METHOD_GET_CONFIG -> Bundle().apply {
                putStringArray(BUNDLE_TARGETS, com.pinghoust.data.SettingsBridge.readBlocking(ctx))
            }
            METHOD_GET_HOOK_STATS -> Bundle().apply {
                putStringArray(BUNDLE_STATS, ModuleCache.readStats(ctx))
            }
            METHOD_PUT_HOOK_STATS -> {
                val lines = extras?.getStringArray(BUNDLE_STATS)
                if (lines != null) ModuleCache.writeStats(ctx, lines)
                Bundle.EMPTY
            }
            METHOD_GET_MODULE_STATE -> Bundle().apply {
                putString(BUNDLE_STATE, ModuleCache.readState(ctx))
            }
            METHOD_PUT_MODULE_STATE -> {
                val state = extras?.getString(BUNDLE_STATE)
                if (state != null) ModuleCache.writeState(ctx, state)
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
        const val METHOD_GET_MODULE_STATE = "GET_MODULE_STATE"
        const val METHOD_PUT_MODULE_STATE = "PUT_MODULE_STATE"
        const val BUNDLE_TARGETS = "targets"
        const val BUNDLE_STATS = "stats"
        const val BUNDLE_STATE = "state"
    }
}

/**
 * Данные, которые system_server передаёт интерфейсу через провайдер.
 *
 * Хранятся в SharedPreferences модуля: провайдер работает в процессе
 * приложения, а system_server общается с ним по Binder.
 */
object ModuleCache {

    private const val PREFS = "pinghoust_stats"
    private const val KEY_STATS = "stats"
    private const val KEY_STATE = "module_state"

    /**
     * Каталог предпочтений модуля, который LSPosed отдаёт через
     * XposedService.getRemotePreferences(group) (apexdata/prefs/<пакет>).
     * Приложение-цель к нему доступа не имеет. Код модуля читает значения
     * через API фреймворка (XposedInterface.getRemotePreferences), а интерфейс
     * модуля пишет их в файл по этому пути.
     */
    private const val LSPD_PREFS_ROOT = "/data/misc/apexdata"

    /** Группа remote preferences для настроек хуков. */
    const val REMOTE_GROUP = "pinghoust"

    /**
     * Пишет значение в remote preferences модуля (файл <apexdata>/prefs/<пакет>/<group>.xml).
     * Вызывается только из интерфейса модуля: приложение-цель доступа к каталогу не имеет.
     */
    @JvmStatic
    fun writeRemoteString(context: android.content.Context, key: String, value: String) {
        try {
            val root = java.io.File(LSPD_PREFS_ROOT)
            var prefsDir: java.io.File? = null
            for (dir in root.listFiles().orEmpty()) {
                if (java.io.File(dir, "prefs").isDirectory) {
                    prefsDir = java.io.File(dir, "prefs/com.pinghoust")
                    break
                }
            }
            if (prefsDir == null) return
            if (!prefsDir.exists() && !prefsDir.mkdirs()) return
            val file = java.io.File(prefsDir, REMOTE_GROUP + ".xml")
            val doc = if (file.exists()) {
                javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            } else {
                val d = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument()
                d.appendChild(d.createElement("map"))
                d
            }
            val map = doc.documentElement
            val existing = map.getElementsByTagName("string")
            var replaced = false
            for (i in 0 until existing.length) {
                val node = existing.item(i)
                if (node.attributes.getNamedItem("name")?.nodeValue == key) {
                    node.textContent = value
                    replaced = true
                }
            }
            if (!replaced) {
                val el = doc.createElement("string")
                el.setAttribute("name", key)
                el.textContent = value
                map.appendChild(el)
            }
            val transformer = javax.xml.transform.TransformerFactory.newInstance().newTransformer()
            transformer.transform(
                javax.xml.transform.dom.DOMSource(doc),
                javax.xml.transform.stream.StreamResult(file),
            )
            file.setReadable(true, false)
            Log.i("PinGhost", "remote preferences: " + key + "=" + value + " -> " + file)
        } catch (t: Throwable) {
            Log.w("PinGhost", "remote preferences write failed: " + t.message)
        }
    }

    /**
     * Пишет значение в remote preferences модуля (файл <apexdata>/prefs/<пакет>/<group>.xml).
     * Вызывается только из интерфейса модуля: приложение-цель доступа к этому каталогу не имеет.
     * LSPosed читает файл при запросе группы и рассылает изменение подписчикам.
     */
    @JvmStatic
    /**
     * Пишет значение в remote preferences модуля (файл <apexdata>/prefs/<пакет>/<group>.xml).
     * Вызывается только из интерфейса модуля: приложение-цель доступа к каталогу не имеет.
     */
    @JvmStatic
    fun writeRemoteString(context: android.content.Context, key: String, value: String) {
        try {
            val root = java.io.File(LSPD_PREFS_ROOT)
            var prefsDir: java.io.File? = null
            for (dir in root.listFiles().orEmpty()) {
                if (java.io.File(dir, "prefs").isDirectory) {
                    prefsDir = java.io.File(dir, "prefs/com.pinghoust")
                    break
                }
            }
            if (prefsDir == null) return
            if (!prefsDir.exists() && !prefsDir.mkdirs()) return
            val file = java.io.File(prefsDir, REMOTE_GROUP + ".xml")
            val doc = if (file.exists()) {
                javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            } else {
                val d = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument()
                d.appendChild(d.createElement("map"))
                d
            }
            val map = doc.documentElement
            val existing = map.getElementsByTagName("string")
            var replaced = false
            for (i in 0 until existing.length) {
                val node = existing.item(i)
                if (node.attributes.getNamedItem("name")?.nodeValue == key) {
                    node.textContent = value
                    replaced = true
                }
            }
            if (!replaced) {
                val el = doc.createElement("string")
                el.setAttribute("name", key)
                el.textContent = value
                map.appendChild(el)
            }
            val transformer = javax.xml.transform.TransformerFactory.newInstance().newTransformer()
            transformer.transform(
                javax.xml.transform.dom.DOMSource(doc),
                javax.xml.transform.stream.StreamResult(file),
            )
            file.setReadable(true, false)
            Log.i("PinGhost", "remote preferences: " + key + "=" + value + " -> " + file)
        } catch (t: Throwable) {
            Log.w("PinGhost", "remote preferences write failed: " + t.message)
        }
    }


    fun writeStats(context: android.content.Context, lines: Array<String>) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_STATS, LinkedHashSet(lines.toList()))
            .apply()
    }

    fun readStats(context: android.content.Context): Array<String> {
        val set = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getStringSet(KEY_STATS, emptySet()) ?: emptySet()
        return set.toTypedArray()
    }

    /** Формат: "<versionName>|<pid>|<timestampMillis>". */
    fun writeState(context: android.content.Context, state: String) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, state)
            .apply()
    }

    fun readState(context: android.content.Context): String =
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_STATE, "") ?: ""
}
