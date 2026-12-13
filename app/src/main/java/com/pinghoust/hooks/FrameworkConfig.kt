package com.pinghoust.hooks

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.Map
import java.util.Set

/**
 * Чтение конфигурации внутри system_server.
 *
 * Порядок источников:
 *  1. ContentProvider модуля (content://com.pinghoust.config);
 *  2. XML-файл DataStore модуля напрямую;
 *  3. пусто - хуки не включаются.
 *
 * Значения кэшируются и перечитываются не чаще раза в 2 секунды,
 * поэтому переключение галочки в интерфейсе подхватывается без перезапуска.
 */
object FrameworkConfig {

    private const val TAG = "PinGhost"
    private const val RELOAD_INTERVAL_MS = 2000L

    const val PROVIDER_AUTHORITY = "com.pinghoust.config"
    val PROVIDER_URI: Uri = Uri.parse("content://$PROVIDER_AUTHORITY")
    const val METHOD_GET_CONFIG = "GET_CONFIG"
    const val BUNDLE_TARGETS = "targets"

    private val PREFS_PATHS = arrayOf(
        "/data/user/0/com.pinghoust/files/datastore/pinghoust_settings.preferences_pb",
        "/data/data/com.pinghoust/files/datastore/pinghoust_settings.preferences_pb",
    )

    @Volatile
    private var cache: Snapshot = Snapshot.EMPTY

    @Volatile
    private var lastLoad = 0L

    /** uid -> включённые hookId */
    class Snapshot(val enabled: Map<Int, Set<String>>) {
        fun isEnabled(uid: Int, hookId: String): Boolean {
            val set = enabled[uid]
            return set != null && set.contains(hookId)
        }

        companion object {
            val EMPTY = Snapshot(Collections.emptyMap())
        }
    }

    @JvmStatic
    fun isEnabled(uid: Int, hookId: String): Boolean {
        reloadIfStale()
        return cache.isEnabled(uid, hookId)
    }

    private fun reloadIfStale() {
        val now = System.currentTimeMillis()
        if (now - lastLoad < RELOAD_INTERVAL_MS) return
        lastLoad = now
        try {
            val snapshot = load()
            if (snapshot != null) cache = snapshot
        } catch (t: Throwable) {
            Log.w(TAG, "reload failed: " + t.message)
        }
    }

    private fun load(): Snapshot? = loadViaProvider() ?: loadViaFile()

    private fun loadViaProvider(): Snapshot? {
        return try {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val thread = activityThreadClass.getMethod("currentActivityThread").invoke(null) ?: return null
            val context = activityThreadClass.getMethod("getSystemContext").invoke(thread) as Context? ?: return null
            val bundle: Bundle = context.contentResolver.call(PROVIDER_URI, METHOD_GET_CONFIG, null, null) ?: return null
            parse(bundle.getStringArray(BUNDLE_TARGETS))
        } catch (t: Throwable) {
            null
        }
    }

    private fun loadViaFile(): Snapshot? {
        for (path in PREFS_PATHS) {
            try {
                val file = File(path)
                if (!file.exists()) continue
                return parseProto(FileInputStream(file).use { it.readBytes() })
            } catch (ignored: Throwable) {
                // пробуем следующий путь
            }
        }
        return null
    }

    /**
     * Формат файла Preferences DataStore (protobuf):
     *  map<string, Value> preferences; Value { oneof { bool, int, string, string_set } }
     * Достаточно найти строковые значения вида "<uid>:<hook1>,<hook2>".
     */
    private fun parseProto(data: ByteArray): Snapshot? {
        val texts = extractStrings(data)
        val targets = HashSet<String>()
        for (s in texts) {
            if (s.matches(Regex("\\d+:[\\w.]+(,[\\w.]+)*"))) targets.add(s)
        }
        return parse(targets.toTypedArray())
    }

    /** Все строки длины 3..4096 из бинарного файла (простой обход protobuf). */
    private fun extractStrings(data: ByteArray): List<String> {
        val result = ArrayList<String>()
        var start = -1
        for (i in data.indices) {
            val b = data[i].toInt() and 0xFF
            val printable = b == 0x2E || b == 0x3A || b == 0x2C || b == 0x5F || b == 0x2D ||
                (b >= 0x30 && b <= 0x39) || (b >= 0x41 && b <= 0x5A) || (b >= 0x61 && b <= 0x7A)
            if (printable) {
                if (start < 0) start = i
            } else {
                if (start >= 0 && i - start >= 3) {
                    result.add(String(data, start, i - start, Charsets.UTF_8))
                }
                start = -1
            }
        }
        if (start >= 0 && data.size - start >= 3) {
            result.add(String(data, start, data.size - start, Charsets.UTF_8))
        }
        return result
    }

    private fun parse(entries: Array<String>?): Snapshot {
        val enabled = HashMap<Int, MutableSet<String>>()
        if (entries != null) {
            for (entry in entries) {
                val colon = entry.indexOf(':')
                if (colon <= 0) continue
                val uid = entry.substring(0, colon).toIntOrNull() ?: continue
                val hooks = entry.substring(colon + 1).split(",").filter { it.isNotBlank() }
                enaabledGet(enabled, uid).addAll(hooks)
            }
        }
        return Snapshot(enabled)
    }

    private fun enaabledGet(map: Map<Int, MutableSet<String>>, uid: Int): MutableSet<String> {
        var set = map[uid]
        if (set == null) {
            set = HashSet()
            map[uid] = set
        }
        return set
    }
}
