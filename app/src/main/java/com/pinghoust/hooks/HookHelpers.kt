package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Method

/**
 * Установка хуков через libxposed API 102.
 *
 * Хук ставится безусловно, решение «вмешиваться или нет» принимается при каждом
 * вызове по Binder.getCallingUid() (см. HookUtil.shouldBypass). Все исходы
 * записываются в HookStats: успех, нейтральные (класс/метод отсутствует,
 * хук не срабатывал) и ошибки.
 */
object HookHelpers {

    /** Что вернуть вместо результата метода при срабатывании хука. */
    enum class Mode {
        /** null (для void-методов и методов, бросающих исключения при ошибке) */
        RETURN_NULL,
        /** true */
        RETURN_TRUE,
        /** false */
        RETURN_FALSE,
        /** текущий объект (this) */
        RETURN_THIS,
    }

    /** Ставит хук на все конкретные (не abstract) перегрузки метода. */
    @JvmStatic
    fun hookAll(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String) {
        var hooked = 0
        var skippedAbstract = 0
        try {
            for (target in clazz.declaredMethods) {
                if (target.name != method) continue
                if (java.lang.reflect.Modifier.isAbstract(target.modifiers)) {
                    // libxposed не может хукать abstract-методы: пропускаем без ошибки.
                    skippedAbstract++
                    continue
                }
                if (hookOne(xposed, clazz, target, mode, hookId)) {
                    hooked++
                }
            }
            if (hooked > 0) {
                HookStats.record(
                    HookStats.GLOBAL_UID, hookId, HookStats.Status.APPLIED,
                    clazz.name + "#" + method + " x" + hooked,
                )
            } else if (skippedAbstract == 0) {
                HookStats.record(
                    HookStats.GLOBAL_UID, hookId, HookStats.Status.METHOD_NOT_FOUND,
                    clazz.name + "#" + method,
                )
            }
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, HookStats.Status.HOOK_ERROR,
                clazz.name + "#" + method + ": " + (t.message ?: t.javaClass.simpleName),
            )
        }
    }

    /** Ставит хук на конкретную перегрузку. */
    @JvmStatic
    fun hook(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String, vararg params: Class<*>) {
        try {
            val target = clazz.getDeclaredMethod(method, *params)
            if (hookOne(xposed, clazz, target, mode, hookId)) {
                HookStats.record(HookStats.GLOBAL_UID, hookId, HookStats.Status.APPLIED, clazz.name + "#" + method)
            } else {
                HookStats.record(HookStats.GLOBAL_UID, hookId, HookStats.Status.HOOK_ERROR, clazz.name + "#" + method)
            }
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, HookStats.Status.METHOD_NOT_FOUND,
                clazz.name + "#" + method + ": " + (t.message ?: t.javaClass.simpleName),
            )
        }
    }

    /** Загружает класс или пишет, что его нет (нейтральный статус). */
    @JvmStatic
    fun loadClass(classLoader: ClassLoader, className: String, hookId: String): Class<*>? {
        return try {
            Class.forName(className, false, classLoader)
        } catch (t: Throwable) {
            HookStats.record(HookStats.GLOBAL_UID, hookId, HookStats.Status.CLASS_NOT_FOUND, className)
            null
        }
    }

    private fun hookOne(xposed: XposedInterface, clazz: Class<*>, target: Method, mode: Mode, hookId: String): Boolean {
        return try {
            target.isAccessible = true
            xposed.hook(target).intercept { chain ->
                val uid = HookUtil.callerUid()
                if (HookUtil.shouldBypass(hookId)) {
                    HookUtil.log(hookId, clazz.name + "#" + target.name)
                    HookStats.markApplied(uid, hookId, clazz.name + "#" + target.name)
                    replace(mode, chain.thisObject, target.returnType)
                } else {
                    // вызов перехвачен, но приложение не входит в цели - нейтральный статус
                    HookStats.record(
                        uid, hookId, HookStats.Status.SKIPPED,
                        clazz.name + "#" + target.name + " uid=" + uid,
                    )
                    chain.proceed()
                }
            }
            true
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, HookStats.Status.HOOK_ERROR,
                clazz.name + "#" + target.name + ": " + (t.message ?: t.javaClass.simpleName),
            )
            false
        }
    }

    /** Подбирает значение по режиму и типу возврата метода. */
    private fun replace(mode: Mode, thisObject: Any?, returnType: Class<*>): Any? = when (mode) {
        Mode.RETURN_TRUE -> if (returnType == Boolean::class.javaPrimitiveType) true else null
        Mode.RETURN_FALSE -> if (returnType == Boolean::class.javaPrimitiveType) false else null
        Mode.RETURN_THIS -> thisObject
        Mode.RETURN_NULL -> when {
            returnType == Boolean::class.javaPrimitiveType -> true
            returnType == Int::class.javaPrimitiveType -> 0
            returnType == Long::class.javaPrimitiveType -> 0L
            List::class.java.isAssignableFrom(returnType) -> ArrayList<Any>()
            Set::class.java.isAssignableFrom(returnType) -> HashSet<Any>()
            Map::class.java.isAssignableFrom(returnType) -> HashMap<Any, Any>()
            else -> null
        }
    }
}
