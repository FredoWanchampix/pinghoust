package com.pinghoust.hooks

import android.util.Log
import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Method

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
 * Хуки ставятся в процессе Mixium (объявленная область модуля) и НЕ проходят
 * через общий фильтр HookUtil.shouldBypass: ему нужны настройки модуля, а
 * приложение-цель не должно иметь к ним доступа. Переключатель из интерфейса
 * читается из LSPosed remote preferences (см. ModuleCache.readRemoteString).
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

        // Переключатель из интерфейса модуля через API фреймворка:
        // xposed.getRemotePreferences() отдаёт предпочтения модуля самому коду
        // модуля (read-only в хукаемом приложении), приложение-цель их не видит.
        // Ключа нет - включено.
        val enabled = try {
            xposed.getRemotePreferences(com.pinghoust.ModuleCache.REMOTE_GROUP)
                .getBoolean("mixium", true)
        } catch (t: Throwable) {
            Log.w(TAG, "Mixium: remote preferences unavailable: " + t.message)
            true
        }
        Log.i(TAG, "Mixium: enabled by remote preferences = " + enabled)
        if (!enabled) return handles

        val appUid = android.os.Process.myUid()

        // y2.e(MainActivity) -> t1: единственная точка сбора всех детектов.
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":shield",
            paramTypes = listOf(TARGET_PACKAGE + ".MainActivity"),
            names = listOf("e"),
        )) {
            // Параметр MainActivity встречается и у других методов: берём только
            // те, что возвращают структуру результата проверки (boolean + List).
            if (emptyShieldResult(target.method.returnTypeName, cl) == null) {
                Log.i(TAG, "Mixium: пропущен " + target.key() + " (не результат проверки)")
                continue
            }
            val method = methodOrNull(cl, target) ?: continue
            hookDirect(xposed, method, appUid) { m ->
                Log.i(TAG, "Mixium: y2.e -> пустой результат (" + target.key() + ")")
                emptyShieldResult(m.returnType.name, cl)
            }?.let { handles.add(it) }
        }

        // NativeGuard.j(Context) -> boolean: не убивать процесс.
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":guard",
            paramTypes = listOf("android.content.Context"),
            returnType = "boolean",
            names = listOf("j"),
        )) {
            val method = methodOrNull(cl, target) ?: continue
            hookDirect(xposed, method, appUid) { true }?.let { handles.add(it) }
        }
        return handles
    }

    private fun methodOrNull(cl: ClassLoader, target: DexTargets.Target): Method? = try {
        target.method.getMethodInstance(cl)
    } catch (t: Throwable) {
        Log.w(TAG, "Mixium: no method for " + target.key() + ": " + t.message)
        null
    }

    /**
     * Ставит хук без общего фильтра по настройкам и возвращает дескриптор.
     * Решение «вмешиваться» уже принято в [install] по remote preferences.
     */
    private fun hookDirect(
        xposed: XposedInterface,
        method: Method,
        appUid: Int,
        replacement: (Method) -> Any?,
    ): Any? {
        val member = method.declaringClass.name + "#" + method.name + "/" + method.parameterCount
        return try {
            method.isAccessible = true
            val handle = xposed.hook(method).intercept { chain ->
                HookStats.markApplied(appUid, HOOK_ID, member, "")
                replacement(method)
            }
            HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, member, HookStats.Status.APPLIED, "")
            handle
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, member, HookStats.Status.HOOK_ERROR,
                t.message ?: t.javaClass.simpleName,
            )
            null
        }
    }

    /**
     * Пустой результат проверки: объект вида t1(false, new ArrayList()).
     *
     * Класс загружается загрузчиком цели [cl] (классы Mixium не видны из
     * загрузчика модуля). Ищется конструктор (boolean, List) у класса,
     * у которого есть поля или методы типов boolean и List.
     * Для чужих типов (void, MainActivity) это сразу даёт null.
     */
    private fun emptyShieldResult(returnTypeName: String, cl: ClassLoader): Any? {
        return try {
            if (returnTypeName == "void" || returnTypeName.startsWith("java.") ||
                returnTypeName.startsWith("android.")
            ) {
                return null
            }
            val returnType = Class.forName(returnTypeName, false, cl)
            val members = returnType.declaredFields.map { it.type } + returnType.methods.map { it.returnType }
            val hasBool = members.any { it == Boolean::class.javaPrimitiveType }
            val hasList = members.any { java.util.List::class.java.isAssignableFrom(it) }
            if (!hasBool || !hasList) return null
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
