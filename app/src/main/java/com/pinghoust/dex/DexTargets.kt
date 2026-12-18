package com.pinghoust.dex

import android.util.Log
import org.luckypray.dexkit.query.FindClass
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.enums.StringMatchType
import org.luckypray.dexkit.query.matchers.ClassMatcher
import org.luckypray.dexkit.query.matchers.MethodMatcher
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

/**
 * Поиск целей в dex по ПРИЗНАКАМ, а не по именам: имена классов и методов
 * обфусцируются и меняются в каждой версии, а сигнатуры, строки, вызовы
 * и модификаторы остаются.
 *
 * ВАЖНО о usingStrings: несколько строк в DexKit означают «ВСЕ строки
 * в одном методе» (логика AND, проверено по исходникам Core/dexkit/
 * dex_item_matcher.cpp), а не «любая из». Поэтому для широких наборов
 * строк используйте [findClassesUsingStrings] (класс ссылается хотя бы на одну)
 * и уже внутри найденных классов ищите методы.
 *
 * Возвращаются MethodData: из них получается реальный java.lang.reflect.Method
 * через getMethodInstance(classLoader).
 */
object DexTargets {

    private const val TAG = "PinGhost"

    /** Метод, который нашёлся в dex по признакам. */
    class Target(val method: MethodData, val where: String) {
        fun key(): String = method.className + "#" + method.name + "/" + method.paramCount
        override fun toString(): String = key() + " (" + where + ")"
    }

    private val cache = HashMap<String, List<Target>>()

    /**
     * Методы, подходящие под признаки:
     * @param paramTypes типы параметров (если заданы);
     * @param strings строки, которые метод использует (все сразу);
     * @param invokes имена вызываемых методов (начало имени);
     * @param returnType тип возврата;
     * @param names точные имена методов (если заданы, остальные отбрасываются).
     */
    fun findMethods(
        paths: List<String>,
        label: String,
        paramTypes: List<String> = emptyList(),
        strings: List<String> = emptyList(),
        invokes: List<String> = emptyList(),
        returnType: String? = null,
        includeAbstract: Boolean = false,
        names: List<String> = emptyList(),
    ): List<Target> {
        val key = buildString {
            append(paths.joinToString(";")).append('|')
            append(label).append('|')
            append(paramTypes.joinToString(",")).append('|')
            append(strings.joinToString(",")).append('|')
            append(invokes.joinToString(",")).append('|')
            append(returnType).append('|')
            append(includeAbstract).append('|')
            append(names.joinToString(","))
        }
        synchronized(cache) { cache[key] }?.let { return it }

        val result = DexKitSession.use(paths) { bridge ->
            bridge.findMethod(
                FindMethod.create().matcher(
                    MethodMatcher.create().apply {
                        if (paramTypes.isNotEmpty()) paramTypes(paramTypes)
                        if (strings.isNotEmpty()) usingStrings(strings, StringMatchType.Contains)
                        if (returnType != null) this.returnType(returnType)
                        for (name in invokes) {
                            addInvoke {
                                this.name(name, StringMatchType.StartsWith)
                            }
                        }
                    }
                )
            ).filter { m ->
                (includeAbstract || !Modifier.isAbstract(m.modifiers)) &&
                    (names.isEmpty() || names.contains(m.name))
            }.map { Target(it, label) }
        }

        Log.i(TAG, "dex targets [" + label + "]: " + result.size + " of " + result.map { it.key() }.take(20))
        synchronized(cache) { cache[key] = result }
        return result
    }

    /**
     * Классы, в которых хотя бы одна из строк [strings] встречается, и в них
     * методы с типами параметров [paramTypes].
     *
     * Семантика строк DexKit (AND) обходится раздельными запросами: класс
     * ищется по каждой строке отдельно, результаты объединяются.
     */
    fun findMethodsInClassesUsingStrings(
        paths: List<String>,
        label: String,
        strings: List<String>,
        paramTypes: List<String>,
    ): List<Target> {
        val key = paths.joinToString(";") + "|" + label + "|class|" +
            strings.joinToString(",") + "|" + paramTypes.joinToString(",")
        synchronized(cache) { cache[key] }?.let { return it }

        val result = DexKitSession.use(paths) { bridge ->
            val found = LinkedHashMap<String, MethodData>()
            for (string in strings) {
                try {
                    val classes = bridge.findClass(
                        FindClass.create().matcher(
                            ClassMatcher.create()
                                .usingStrings(listOf(string), StringMatchType.Contains)
                        )
                    )
                    for (classData in classes) {
                        for (m in classData.methods) {
                            if (Modifier.isAbstract(m.modifiers) || m.isConstructor) continue
                            if (m.paramTypeNames.map { it.replace('/', '.') } != paramTypes) continue
                            found[m.className + "#" + m.name + "/" + m.paramCount] = m
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "class query failed for [" + string + "]: " + t.message)
                }
            }
            found.values.toList().map { Target(it, label) }
        }

        Log.i(TAG, "dex targets [" + label + "]: " + result.size + " of " + result.map { it.key() }.take(20))
        synchronized(cache) { cache[key] = result }
        return result
    }

    /**
     * Не-abstract методы классов, реализующих интерфейс [interfaceName]
     * (например javax.net.ssl.HostnameVerifier), с именами из [names].
     */
    fun findMethodsImplementing(
        paths: List<String>,
        label: String,
        interfaceName: String,
        names: List<String>,
    ): List<Target> {
        val key = paths.joinToString(";") + "|" + label + "|iface|" + interfaceName + "|" + names.joinToString(",")
        synchronized(cache) { cache[key] }?.let { return it }

        val result = DexKitSession.use(paths) { bridge ->
            val classes = bridge.findClass(
                FindClass.create().matcher(
                    ClassMatcher.create().interfaces {
                        add(ClassMatcher.create().className(interfaceName))
                    }
                )
            )
            classes.flatMap { classData ->
                classData.methods
                    .filter { m -> !Modifier.isAbstract(m.modifiers) && names.contains(m.name) }
                    .map { m -> Target(m, label) }
            }
        }

        Log.i(TAG, "dex targets [" + label + "]: " + result.size + " of " + result.map { it.key() }.take(20))
        synchronized(cache) { cache[key] = result }
        return result
    }

    /** Сбрасывает кэш (после обновления APK или hot reload). */
    fun clear() {
        synchronized(cache) { cache.clear() }
    }
}
