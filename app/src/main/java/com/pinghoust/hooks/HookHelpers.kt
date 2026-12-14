package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * Установка хуков через libxposed API 102.
 *
 * Хук ставится безусловно, решение «вмешиваться или нет» принимается при каждом
 * вызове по Binder.getCallingUid() (см. HookUtil.shouldBypass). Все исходы
 * записываются в HookStats ПО КАЖДОМУ МЕТОДУ: категория (hookId) -> класс#метод.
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

    /**
     * Ставит хук на все конкретные (не abstract) перегрузки метода
     * и записывает результат по каждой перегрузке.
     */
    @JvmStatic
    fun hookAll(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String) {
        try {
            for (target in clazz.declaredMethods) {
                if (target.name != method) continue
                if (Modifier.isAbstract(target.modifiers)) {
                    // libxposed не может хукать abstract-методы: это не ошибка,
                    // метод живёт в конкретной реализации.
                    continue
                }
                hookOne(xposed, clazz, target, mode, hookId)
            }
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, member(clazz, method), HookStats.Status.HOOK_ERROR,
                t.message ?: t.javaClass.simpleName,
            )
        }
    }

    /** Ставит хук на конкретную перегрузку. */
    @JvmStatic
    fun hook(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String, vararg params: Class<*>) {
        try {
            val target = clazz.getDeclaredMethod(method, *params)
            hookOne(xposed, clazz, target, mode, hookId)
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, member(clazz, method), HookStats.Status.METHOD_NOT_FOUND,
                t.message ?: t.javaClass.simpleName,
            )
        }
    }

    /** Загружает класс или пишет, что его нет (нейтральный статус). */
    @JvmStatic
    fun loadClass(classLoader: ClassLoader, className: String, hookId: String): Class<*>? {
        return try {
            Class.forName(className, false, classLoader)
        } catch (t: Throwable) {
            HookStats.record(HookStats.GLOBAL_UID, hookId, className, HookStats.Status.CLASS_NOT_FOUND, "")
            null
        }
    }

    /** "Класс#метод/число параметров" для статистики: перегрузки не сливаются. */
    @JvmStatic
    fun member(clazz: Class<*>, method: String): String = clazz.name + "#" + method

    @JvmStatic
    fun member(clazz: Class<*>, method: java.lang.reflect.Method): String =
        clazz.name + "#" + method.name + "/" + method.parameterCount

    private fun hookOne(xposed: XposedInterface, clazz: Class<*>, target: Method, mode: Mode, hookId: String): Boolean {
        val member = member(clazz, target)
        return try {
            target.isAccessible = true
            xposed.hook(target).intercept { chain ->
                val uid = HookUtil.callerUid()
                if (HookUtil.shouldBypass(hookId)) {
                    HookUtil.log(hookId, member)
                    HookStats.markApplied(uid, hookId, member, "")
                    replace(mode, chain.thisObject, target.returnType)
                } else {
                    // Запись о каждом пропуске была бы шумом на каждом вызове системы:
                    // фиксируем только первый пропуск для этой пары uid+метод.
                    if (HookStats.get(uid, hookId)?.member != member) {
                        HookStats.record(uid, hookId, member, HookStats.Status.SKIPPED, "uid=" + uid)
                    }
                    chain.proceed()
                }
            }
            HookStats.record(HookStats.GLOBAL_UID, hookId, member, HookStats.Status.APPLIED, "")
            true
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, member, HookStats.Status.HOOK_ERROR,
                t.message ?: t.javaClass.simpleName,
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
