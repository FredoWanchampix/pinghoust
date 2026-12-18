package com.pinghoust.dex

import android.util.Log
import org.luckypray.dexkit.DexKitBridge

/**
 * Держит один DexKitBridge на APK: создание моста дорогое, поэтому оно
 * делается один раз на путь APK и переиспользуется.
 *
 * Все вызовы синхронизированы: мост не рассчитан на параллельные запросы
 * из нескольких потоков system_server.
 */
object DexKitSession {

    private const val TAG = "PinGhost"

    private class Holder(val path: String, val bridge: DexKitBridge)

    @Volatile
    private var holder: Holder? = null

    /**
     * Выполняет запрос к dex-файлу APK. Если APK сменился (обновилось
     * приложение), старый мост закрывается и открывается новый.
     */
    @Synchronized
    fun <T> use(apkPath: String, query: (DexKitBridge) -> T): T? {
        return try {
            var h = holder
            if (h == null || h.path != apkPath) {
                h?.bridge?.close()
                h = Holder(apkPath, DexKitBridge.create(apkPath))
                holder = h
            }
            query(h.bridge)
        } catch (t: Throwable) {
            Log.w(TAG, "dexkit query failed for " + apkPath + ": " + t.javaClass.simpleName + ": " + t.message)
            null
        }
    }

    /** Закрывает мост (hot reload, выгрузка модуля). */
    @Synchronized
    fun close() {
        try {
            holder?.bridge?.close()
        } catch (ignored: Throwable) {
        }
        holder = null
    }
}
