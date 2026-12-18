package com.pinghoust.hooks

import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.io.File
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

    private const val TAG = "PinGhost"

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
     * Все dex-файлы загрузчика (BaseDexClassLoader): APK приложения или
     * JAR/DEX/ZIP фреймворка. В system_server фреймворк разложен по нескольким
     * файлам (framework.jar, services.jar, ...), и нужный класс может быть
     * в любом из них. DexKit принимает DEX, APK, JAR и ZIP.
     */
    @JvmStatic
    fun dexPathsOf(classLoader: ClassLoader): List<String> {
        val result = LinkedHashSet<String>()
        try {
            // pathList объявлено в BaseDexClassLoader, а не в ClassLoader:
            // getDeclaredField ищет только в самом классе, поэтому идём по иерархии.
            var cls: Class<*>? = classLoader.javaClass
            var pathListField: java.lang.reflect.Field? = null
            while (cls != null && pathListField == null) {
                pathListField = try {
                    cls.getDeclaredField("pathList")
                } catch (e: NoSuchFieldException) {
                    null
                }
                cls = cls.superclass
            }
            if (pathListField != null) {
                pathListField.isAccessible = true
                val pathList = pathListField.get(classLoader)
                if (pathList != null) {
                    val dexElementsField = pathList.javaClass.getDeclaredField("dexElements")
                    dexElementsField.isAccessible = true
                    val elements = dexElementsField.get(pathList) as? Array<*>
                    if (elements != null) {
                        for (element in elements) {
                            if (element == null) continue
                            val fileField = element.javaClass.getDeclaredField("path")
                            fileField.isAccessible = true
                            // В разных версиях ART поле path - это String или java.io.File.
                            val raw = fileField.get(element)
                            val path = when (raw) {
                                is String -> raw
                                is java.io.File -> raw.absolutePath
                                else -> raw?.toString()
                            }
                            if (isDexPath(path)) result.add(path!!)
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "dexPathsOf via class loader failed: " + t.javaClass.simpleName + ": " + t.message)
        }
        // Запасной путь: java.class.path system_server содержит все фреймворковые jar.
        try {
            for (path in System.getProperty("java.class.path").orEmpty().split(File.pathSeparator)) {
                if (isDexPath(path)) result.add(path)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "dexPathsOf via java.class.path failed: " + t.message)
        }
        Log.i(TAG, "dex paths: " + result.size + " " + result)
        return result.toList()
    }

    private fun isDexPath(path: String?): Boolean =
        path != null && (path.endsWith(".apk") || path.endsWith(".jar") ||
                path.endsWith(".dex") || path.endsWith(".zip"))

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
