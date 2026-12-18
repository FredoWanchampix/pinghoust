package com.pinghoust

import android.util.Log
import com.pinghoust.hooks.MixiumHooks
import io.github.libxposed.api.XposedInterface

/**
 * Установка хуков обхода защитных проверок Mixium в его процессе.
 *
 * В отличие от HookInstaller (system_server), здесь нет публикации статистики
 * через провайдер: процесс Mixium к провайдеру модуля не обращается.
 * Итог работы виден в logcat с тегом PinGhost.
 */
object MixiumInstaller {

    private const val TAG = "PinGhost"

    @Volatile
    private var installed = false

    private val handles = java.util.Collections.synchronizedList(ArrayList<Any>())

    /** Снимает установленные хуки (hot reload). */
    @Synchronized
    @JvmStatic
    fun unhookAll() {
        for (handle in handles) {
            try {
                handle.javaClass.getMethod("unhook").invoke(handle)
            } catch (ignored: Throwable) {
            }
        }
        handles.clear()
        installed = false
    }

    @JvmStatic
    fun reset() {
        installed = false
    }

    @Synchronized
    @JvmStatic
    fun install(xposed: XposedInterface, classLoader: ClassLoader) {
        if (installed) return
        installed = true
        Log.i(TAG, "Mixium install start, pid=" + android.os.Process.myPid())
        handles.addAll(MixiumHooks.install(xposed, classLoader))
        Log.i(TAG, "Mixium hooks installed, handles=" + handles.size)
    }
}
