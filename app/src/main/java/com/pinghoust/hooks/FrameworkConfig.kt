package com.pinghoust.hooks

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.util.HashMap
import java.util.HashSet

/**
 * Чтение конфигурации внутри system_server.
 *
 * Порядок источников:
 *  1. ContentProvider модуля (content://com.pinghoust.config);
 *  2. файл DataStore модуля напрямую;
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

    /** Путь к файлу настроек модуля (DataStore). */
    private const val SETTINGS_FILE = "files/datastore/pinghoust_settings.preferences_pb"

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
            val EMPTY = Snapshot(emptyMap())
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
            if (snapshot != null) {
                cache = snapshot
            } else {
                // Конфиг недоступен (провайдер и файл): не держим старые цели,
                // иначе хуки продолжали бы работать по устаревшим данным.
                cache = Snapshot.EMPTY
            }
        } catch (t: Throwable) {
            Log.w(TAG, "reload failed: " + t.message)
        }
    }

    private fun load(): Snapshot? = loadViaProvider() ?: loadViaFile()

    private fun loadViaProvider(): Snapshot? {
        return try {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val thread = activityThreadClass.getMethod("currentActivityThread").invoke(null) ?: return null
            // В system_server есть getSystemContext(), в процессе приложения
            // (Mixium) он пуст: там работает собственный контекст приложения.
            var context = activityThreadClass.getMethod("getSystemContext").invoke(thread) as Context?
            if (context == null) {
                context = activityThreadClass.getMethod("currentApplication").invoke(null) as Context?
            }
            if (context == null) {
                Log.w(TAG, "config: no context")
                return null
            }
            // ContentResolver.call() берёт имя вызывающего пакета из extras
            // (ключ android:remote_calling_package). Модуль в процессе Mixium
            // числится как пакет android, а uid у него - uid Mixium, поэтому
            // передаём настоящий пакет процесса: пакет соответствует uid.
            val extras = Bundle()
            extras.putString("android:remote_calling_package", context.packageName)
            val bundle: Bundle = context.contentResolver.call(PROVIDER_URI, METHOD_GET_CONFIG, null, extras)
                ?: run {
                    Log.w(TAG, "config: provider returned null")
                    return null
                }
            val targets = bundle.getStringArray(BUNDLE_TARGETS)
            Log.i(TAG, "config: provider returned " + (targets?.size ?: -1) + " targets")
            parse(targets)
        } catch (t: Throwable) {
            Log.w(TAG, "config: provider failed: " + t.javaClass.simpleName + ": " + t.message)
            null
        }
    }

    /**
     * Прямое чтение файла настроек модуля.
     *
     * В процессе Mixium провайдер модуля недоступен, а /data/data/com.pinghoust
     * закрыт правами и SELinux. Зато Mixium - приложение с доступом ко всему
     * хранилищу, поэтому файл читается через namespace процесса модуля:
     * /proc/<pid com.pinghoust>/root/....
     */
    private fun loadViaFile(): Snapshot? {
        val paths = ArrayList<String>()
        paths.add("/data/user/0/com.pinghoust/" + SETTINGS_FILE)
        paths.add("/data/data/com.pinghoust/" + SETTINGS_FILE)
        modulePid()?.let { paths.add("/proc/" + it + "/root/data/data/com.pinghoust/" + SETTINGS_FILE) }
        for (path in paths) {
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

    /** pid процесса приложения модуля (его namespace видит файл настроек). */
    private fun modulePid(): Int? {
        return try {
            for (dir in java.io.File("/proc").listFiles().orEmpty()) {
                val pid = dir.name.toIntOrNull() ?: continue
                val cmdline = try {
                    java.io.File(dir, "cmdline").readText().trim('\u0000', ' ')
                } catch (t: Throwable) {
                    continue
                }
                if (cmdline == "com.pinghoust") return pid
            }
            null
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * Файл Preferences DataStore (protobuf): ищем строки вида "<uid>:<hook1>,<hook2>".
     */
    private fun parseProto(data: ByteArray): Snapshot? {
        val targets = HashSet<String>()
        for (s in extractStrings(data)) {
            if (s.matches(Regex("\\d+:[\\w.]+(,[\\w.]+)*"))) targets.add(s)
        }
        return parse(targets.toTypedArray())
    }

    /** Все печатные строки из бинарного файла (простой обход protobuf). */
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
                enabled.getOrPut(uid) { HashSet() }.addAll(hooks)
            }
        }
        return Snapshot(enabled.mapValues { it.value.toSet() })
    }
}
