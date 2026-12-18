package com.pinghoust.dex

import android.util.Log
import org.luckypray.dexkit.DexKitBridge

/**
 * Держит DexKitBridge на каждый dex-файл: создание моста дорогое, поэтому оно
 * делается один раз на путь и переиспользуется.
 *
 * Все вызовы синхронизированы: мост не рассчитан на параллельные запросы
 * из нескольких потоков system_server.
 */
object DexKitSession {

    private const val TAG = "PinGhost"

    private val bridges = HashMap<String, DexKitBridge>()

    /**
     * Выполняет запрос по списку dex-файлов. Возвращает первый НЕПУСТОЙ
     * результат: нужный класс может лежать в любом dex загрузчика
     * (framework.jar, services.jar, ...), а не только в первом.
     *
     * Ошибка одного файла не останавливает перебор: следующий всё равно пробуется.
     */
    @Synchronized
    fun <T> use(paths: List<String>, query: (DexKitBridge) -> List<T>): List<T> {
        for (path in paths) {
            val bridge = try {
                bridges[path] ?: DexKitBridge.create(path).also { bridges[path] = it }
            } catch (t: Throwable) {
                Log.w(TAG, "dexkit open failed for " + path + ": " + t.javaClass.simpleName + ": " + t.message)
                continue
            }
            val result = try {
                query(bridge)
            } catch (t: Throwable) {
                Log.w(TAG, "dexkit query failed for " + path + ": " + t.javaClass.simpleName + ": " + t.message)
                emptyList()
            }
            if (result.isNotEmpty()) return result
        }
        return emptyList()
    }

    /** Закрывает все мосты (hot reload, выгрузка модуля). */
    @Synchronized
    fun close() {
        for (bridge in bridges.values) {
            try {
                bridge.close()
            } catch (ignored: Throwable) {
            }
        }
        bridges.clear()
    }
}
