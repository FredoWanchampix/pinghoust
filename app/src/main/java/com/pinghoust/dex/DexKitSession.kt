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
     * DexKit не грузит свою нативную библиотеку сам: это обязан сделать
     * вызывающий код (README DexKit: System.loadLibrary("dexkit")).
     * Загружаем один раз перед первым обращением к мосту.
     */
    private fun loadNative() {
        try {
            System.loadLibrary("dexkit")
            Log.i(TAG, "dexkit native library loaded")
        } catch (t: Throwable) {
            Log.w(TAG, "System.loadLibrary(dexkit) failed (" + t.javaClass.simpleName + "), trying absolute paths")
            for (path in candidateLibraryPaths()) {
                try {
                    System.load(path)
                    Log.i(TAG, "dexkit native library loaded from " + path)
                    return
                } catch (e: Throwable) {
                    Log.w(TAG, "load " + path + " failed: " + e.javaClass.simpleName + ": " + e.message)
                }
            }
        }
    }

    /**
     * Реальные пути к libdexkit.so. LspModuleClassLoader не ищет нативные
     * библиотеки в своём APK (в логе: couldn't find "libdexkit.so"), поэтому
     * берём каталоги нативных библиотек загрузчика модуля напрямую и
     * разворачиваем zip-путь "base.apk!/lib/<abi>" в настоящий каталог
     * распакованных библиотек "<каталог установки>/lib/<abi>".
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
                            val candidates = listOf(abi, abi.substringBefore('-'))
                            for (candidate in candidates) {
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
     * Выполняет запрос по списку dex-файлов. Возвращает первый НЕПУСТОЙ
     * результат: нужный класс может лежать в любом dex загрузчика
     * (framework.jar, services.jar, ...), а не только в первом.
     *
     * Ошибка одного файла не останавливает перебор: следующий всё равно пробуется.
     */
    @Synchronized
    fun <T> use(paths: List<String>, query: (DexKitBridge) -> List<T>): List<T> {
        loadNative()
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
