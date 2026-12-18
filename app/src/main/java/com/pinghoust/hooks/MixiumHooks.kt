package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Обход защитных проверок окружения Mixium (com.mixagent.ai).
 *
 * Все причины блокировки собираются в одном методе y2.e(MainActivity):
 * user CA, пакеты инструментов, пути Frida/LSPosed, порты, отладчик, прокси,
 * строки /proc/self/maps (frida, lsposed, xposed, zygisk), потоки и файлы
 * в хранилище. Пустой результат = детектов нет.
 *
 * Дополнительно NativeGuard.j(Context) возвращает true: иначе onCreate
 * завершает процесс (finishAffinity + killProcess).
 *
 * Методы ищутся DexKit по имени и сигнатуре, без привязки к именам классов:
 * в Mixium классы обфусцированы (y2, t1, NativeGuard) и меняются в версиях.
 */
object MixiumHooks {

    private const val HOOK_ID = "mixium"
    private const val TARGET_PACKAGE = "com.mixagent.ai"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles

        // y2.e(MainActivity) -> t1: единственная точка сбора всех детектов.
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":shield",
            paramTypes = listOf(TARGET_PACKAGE + ".MainActivity"),
            // t1 - обфусцированное имя класса результата в Mixium 1.5;
            // ищем по параметру MainActivity и имени e, чтобы не зависеть от него.
            returnType = null,
            names = listOf("e"),
        )) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
                continue
            }
            // shouldBypass уже проверен в HookHelpers.hookOne: сюда попадаем,
            // только когда Mixium есть в целях и хук включён.
            val mode = HookHelpers.Mode.Replace { _ ->
                emptyShieldResult(method.returnType)
            }
            val handle = HookHelpers.hook(xposed, method, mode, HOOK_ID)
            if (handle != null) handles.add(handle)
        }

        // NativeGuard.j(Context) -> boolean: не убивать процесс.
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":guard",
            paramTypes = listOf("android.content.Context"),
            returnType = "boolean",
            // j(Context) есть в обфусцированном классе, поэтому дополнительно
            // принимаем любой boolean(Context): лишние цели проверяются
            // именем метода j на стороне Java.
            names = listOf("j"),
        )) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_TRUE, HOOK_ID)
            if (handle != null) handles.add(handle)
        }
        return handles
    }

    /** Пустой результат проверки: t1(false, new ArrayList()) без знания конструктора. */
    private fun emptyShieldResult(returnType: Class<*>): Any? {
        return try {
            val ctor = returnType.declaredConstructors.firstOrNull { c ->
                c.parameterTypes.size == 2 &&
                    c.parameterTypes[0] == Boolean::class.javaPrimitiveType &&
                    java.util.List::class.java.isAssignableFrom(c.parameterTypes[1])
            } ?: return null
            ctor.isAccessible = true
            ctor.newInstance(false, ArrayList<Any>())
        } catch (t: Throwable) {
            null
        }
    }
}
