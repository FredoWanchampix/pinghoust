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

    @Volatile
    private var nativeLoaded = false

    /**
     * DexKit не грузит свою нативную библиотеку сам: это обязан сделать
     * вызывающий код (README DexKit: System.loadLibrary("dexkit")).
     *
     * LspModuleClassLoader не ищет .so в APK модуля, поэтому loadLibrary
     * падает, и библиотека грузится по абсолютному пути из каталога
     * нативных библиотек установленного модуля.
     */
    private fun loadNative() {
        if (nativeLoaded) return
        try {
            System.loadLibrary("dexkit")
            nativeLoaded = true
            Log.i(TAG, "dexkit native library loaded")
            return
        } catch (t: Throwable) {
            Log.i(TAG, "System.loadLibrary(dexkit) unavailable (" + t.javaClass.simpleName + "), using absolute path")
        }
        for (path in candidateLibraryPaths()) {
            try {
                System.load(path)
                nativeLoaded = true
                Log.i(TAG, "dexkit native library loaded from " + path)
                return
            } catch (e: Throwable) {
                Log.w(TAG, "load " + path + " failed: " + e.javaClass.simpleName + ": " + e.message)
            }
        }
        Log.e(TAG, "dexkit native library not loaded")
    }

    /**
     * Реальные пути к libdexkit.so: каталоги нативных библиотек загрузчика
     * модуля, где zip-путь "base.apk!/lib/<abi>" разворачивается в настоящий
     * каталог распакованных библиотек "<каталог установки>/lib/<abi>".
     */
    private fun candidateLibraryPaths(): List<String> {
        val result = ArrayList<String>()
        try {
            val cl = DexKitSession::class.java.classLoader
            var cls: Class<*>? = cl?.javaClass
            while (cls != null) {
                val pathList = try {
                    val f = cls.getDeclaredField("pathList")
                    f.isAccessible = true
                    f.get(cl)
                } catch (e: NoSuchFieldException) {
                    null
                }
                if (pathList != null) {
                    val field = pathList.javaClass.getDeclaredField("nativeLibraryDirectories")
                    field.isAccessible = true
                    val dirs = field.get(pathList) as? List<*>
                    for (dir in dirs ?: emptyList<Any?>()) {
                        val path = when (dir) {
                            is java.io.File -> dir.absolutePath
                            else -> dir?.toString()
                        } ?: continue
                        val marker = "!/lib/"
                        if (path.contains(marker)) {
                            val apkDir = path.substringBefore(marker)
                            val abi = path.substringAfter(marker)
                            val libDir = java.io.File(java.io.File(apkDir).parentFile, "lib")
                            // На диске ABI может называться иначе, чем в пути внутри APK
                            // (arm64-v8a -> arm64): берём каталог, где файл реально есть.
                            for (candidate in listOf(abi, abi.substringBefore('-'))) {
                                val file = java.io.File(java.io.File(libDir, candidate), "libdexkit.so")
                                if (file.exists()) {
                                    result.add(file.absolutePath)
                                    break
                                }
                            }
                        } else {
                            result.add(path + "/libdexkit.so")
                        }
                    }
                    break
                }
                cls = cls.superclass
            }
        } catch (t: Throwable) {
            Log.w(TAG, "native library dirs failed: " + t.message)
        }
        return result.distinct()
    }

    /**
     * Выполняет запрос по списку dex-файлов и возвращает первый НЕПУСТОЙ
     * результат: нужный класс может лежать в любом dex загрузчика
     * (framework.jar, services.jar, conscrypt.jar, ...).
     *
     * Мост, который ничего не нашёл, закрывается сразу: держать открытыми
     * десятки разобранных jar в system_server нельзя (память).
     */
    @Synchronized
    fun <T> use(paths: List<String>, query: (DexKitBridge) -> List<T>): List<T> {
        loadNative()
        if (!nativeLoaded) return emptyList()
        for (path in paths) {
            var bridge = bridges[path]
            val isNew = bridge == null
            if (bridge == null) {
                bridge = try {
                    DexKitBridge.create(path)
                } catch (t: Throwable) {
                    Log.w(TAG, "dexkit open failed for " + path + ": " + t.javaClass.simpleName + ": " + t.message)
                    continue
                }
            }
            val result = try {
                query(bridge)
            } catch (t: Throwable) {
                Log.w(TAG, "dexkit query failed for " + path + ": " + t.javaClass.simpleName + ": " + t.message)
                emptyList()
            }
            if (result.isNotEmpty()) {
                bridges[path] = bridge
                return result
            }
            if (isNew) {
                try {
                    bridge.close()
                } catch (ignored: Throwable) {
                }
            }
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
