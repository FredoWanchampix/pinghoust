package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Method

/**
 * Установка хуков через libxposed API 102.
 *
 * Одна hooker-реализация: если хук для текущего uid включён, подменяем
 * результат метода, иначе вызываем оригинал (chain.proceed()).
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

    /** Ставит хук на все перегрузки метода с указанным именем. */
    @JvmStatic
    fun hookAll(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String) {
        try {
            for (target in clazz.declaredMethods) {
                if (target.name == method) hookOne(xposed, clazz, target, mode, hookId)
            }
        } catch (ignored: Throwable) {
        }
    }

    /** Ставит хук на конкретную перегрузку. */
    @JvmStatic
    fun hook(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String, vararg params: Class<*>) {
        try {
            val target = clazz.getDeclaredMethod(method, *params)
            hookOne(xposed, clazz, target, mode, hookId)
        } catch (ignored: Throwable) {
        }
    }

    private fun hookOne(xposed: XposedInterface, clazz: Class<*>, target: Method, mode: Mode, hookId: String) {
        try {
            target.isAccessible = true
            xposed.hook(target).intercept { chain ->
                if (HookUtil.shouldBypass(hookId)) {
                    HookUtil.log(hookId, clazz.name + "#" + target.name)
                    replace(mode, chain.thisObject, target.returnType)
                } else {
                    chain.proceed()
                }
            }
        } catch (ignored: Throwable) {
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
