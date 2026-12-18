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
 *
 * Методы возвращают дескрипторы установленных хуков: их хранит HookInstaller
 * и снимает при hot reload.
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
     * Путь к файлу, из которого загружен класс-загрузчик (BaseDexClassLoader):
     * APK приложения или JAR/DEX фреймворка (в system_server это
     * framework.jar/services.jar). DexKit принимает DEX, APK, JAR и ZIP.
     */
    @JvmStatic
    fun apkPathOf(classLoader: ClassLoader): String? {
        return try {
            val field = ClassLoader::class.java.getDeclaredField("pathList")
            field.isAccessible = true
            val pathList = field.get(classLoader) ?: return null
            val dexElementsField = pathList.javaClass.getDeclaredField("dexElements")
            dexElementsField.isAccessible = true
            val elements = dexElementsField.get(pathList) as? Array<*> ?: return null
            for (element in elements) {
                if (element == null) continue
                val fileField = element.javaClass.getDeclaredField("path")
                fileField.isAccessible = true
                val path = fileField.get(element) as? String
                if (path != null && (path.endsWith(".apk") || path.endsWith(".jar") ||
                        path.endsWith(".dex") || path.endsWith(".zip"))
                ) {
                    return path
                }
            }
            null
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * Ставит хук на все конкретные (не abstract) перегрузки метода
     * и записывает результат по каждой перегрузке.
     */
    @JvmStatic
    fun hookAll(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String): List<Any> {
        val handles = ArrayList<Any>()
        try {
            for (target in clazz.declaredMethods) {
                if (target.name != method) continue
                if (Modifier.isAbstract(target.modifiers)) {
                    // libxposed не может хукать abstract-методы: это не ошибка,
                    // метод живёт в конкретной реализации.
                    continue
                }
                hookOne(xposed, clazz, target, mode, hookId)?.let { handles.add(it) }
            }
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, member(clazz, method), HookStats.Status.HOOK_ERROR,
                t.message ?: t.javaClass.simpleName,
            )
        }
        return handles
    }

    /** Ставит хук на конкретную перегрузку. */
    @JvmStatic
    fun hook(xposed: XposedInterface, clazz: Class<*>, method: String, mode: Mode, hookId: String, vararg params: Class<*>): Any? {
        return try {
            val target = clazz.getDeclaredMethod(method, *params)
            hookOne(xposed, clazz, target, mode, hookId)
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, member(clazz, method), HookStats.Status.METHOD_NOT_FOUND,
                t.message ?: t.javaClass.simpleName,
            )
            null
        }
    }

    /** Ставит хук на уже полученный Method. */
    @JvmStatic
    fun hook(xposed: XposedInterface, target: Method, mode: Mode, hookId: String): Any? {
        return hookOne(xposed, target.declaringClass, target, mode, hookId)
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

    /** "Класс#метод" для статистики. */
    @JvmStatic
    fun member(clazz: Class<*>, method: String): String = clazz.name + "#" + method

    @JvmStatic
    fun member(clazz: Class<*>, method: Method): String =
        clazz.name + "#" + method.name + "/" + method.parameterCount

    private fun hookOne(xposed: XposedInterface, clazz: Class<*>, target: Method, mode: Mode, hookId: String): Any? {
        val member = member(clazz, target)
        return try {
            target.isAccessible = true
            val handle = xposed.hook(target).intercept { chain ->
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
            handle
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, hookId, member, HookStats.Status.HOOK_ERROR,
                t.message ?: t.javaClass.simpleName,
            )
            null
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
