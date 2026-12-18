package com.pinghoust.hooks

import android.content.Context
import android.os.Binder
import android.util.Log
import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Обход защитных проверок окружения Mixium (com.mixagent.ai).
 *
 * Все причины блокировки собираются в одном методе y2.e(MainActivity):
 * user CA, пакеты инструментов, пути Frida/LSPosed, порты, отладчик, прокси,
 * строки /proc/self/maps (frida, lsposed, xposed, zygisk), потоки и файлы
 * в хранилище. Пустой результат = детектов нет, экран SECURITY BLOCK не виден.
 *
 * Дополнительно NativeGuard.j(Context) возвращает true: иначе onCreate
 * завершает процесс (finishAffinity + killProcess).
 *
 * Хуки ставятся в процессе Mixium (объявленная область модуля), поэтому
 * Binder.getCallingUid() там не uid приложения, а локальный вызов.
 *
 * Методы ищутся DexKit по имени и сигнатуре, без привязки к именам классов:
 * в Mixium они обфусцированы (y2, t1, NativeGuard) и меняются в версиях.
 */
object MixiumHooks {

    private const val HOOK_ID = "mixium"
    private const val TAG = "PinGhost"
    private const val TARGET_PACKAGE = "com.mixagent.ai"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) {
            Log.w(TAG, "Mixium: dex paths are empty")
            return handles
        }
        val enabled = isEnabled()

        // y2.e(MainActivity) -> t1: единственная точка сбора всех детектов.
        val shieldTargets = DexTargets.findMethods(
            dexPaths, HOOK_ID + ":shield",
            paramTypes = listOf(TARGET_PACKAGE + ".MainActivity"),
            names = listOf("e"),
        )
        Log.i(TAG, "Mixium shield targets: " + shieldTargets.size)
        for (target in shieldTargets) {
            // Параметр MainActivity встречается и у других методов: берём только
            // те, что возвращают структуру результата проверки (boolean + List).
            if (emptyShieldResult(target.method.returnTypeName) == null) {
                Log.i(TAG, "Mixium: пропущен " + target.key() + " (не результат проверки)")
                continue
            }
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                Log.w(TAG, "Mixium: no method for " + target.key() + ": " + t.message)
                continue
            }
            if (!enabled) {
                Log.i(TAG, "Mixium: хук выключен в настройках, метод не перехватывается: " + target.key())
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.REPLACE, HOOK_ID) { _ ->
                Log.i(TAG, "Mixium: y2.e -> пустой результат (" + target.key() + ")")
                emptyShieldResult(method.returnType.name)
            }
            if (handle != null) handles.add(handle)
        }

        // NativeGuard.j(Context) -> boolean: не убивать процесс.
        val guardTargets = DexTargets.findMethods(
            dexPaths, HOOK_ID + ":guard",
            paramTypes = listOf("android.content.Context"),
            returnType = "boolean",
            names = listOf("j"),
        )
        Log.i(TAG, "Mixium guard targets: " + guardTargets.size)
        if (enabled) {
            for (target in guardTargets) {
                val method = try {
                    target.method.getMethodInstance(cl)
                } catch (t: Throwable) {
                    continue
                }
                val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_TRUE, HOOK_ID)
                if (handle != null) handles.add(handle)
            }
        }
        return handles
    }

    /**
     * Включён ли обход для Mixium: цели хранятся в настройках модуля
     * (DataStore "targets" в виде "<uid>:<hook1>,<hook2>").
     */
    private fun isEnabled(): Boolean {
        val uid = android.os.Process.myUid()
        val enabled = FrameworkConfig.isEnabled(uid, HOOK_ID)
        Log.i(TAG, "Mixium: uid=" + uid + " hook=" + HOOK_ID + " enabled=" + enabled)
        return enabled
    }

    /** Пустой результат проверки: t1(false, new ArrayList()) без знания имени класса. */
    private fun emptyShieldResult(returnTypeName: String): Any? {
        return try {
            val returnType = Class.forName(returnTypeName, false, javaClass.classLoader)
            val ctor = returnType.declaredConstructors.firstOrNull { c ->
                c.parameterTypes.size == 2 &&
                    c.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
                    java.util.List::class.java.isAssignableFrom(c.parameterTypes[1])
            } ?: return null
            ctor.isAccessible = true
            ctor.newInstance(false, ArrayList<Any>())
        } catch (t: Throwable) {
            Log.w(TAG, "Mixium: emptyShieldResult failed: " + t.message)
            null
        }
    }
}
