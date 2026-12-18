package com.pinghoust.dex

import android.util.Log
import org.luckypray.dexkit.query.FindClass
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.query.enums.StringMatchType
import org.luckypray.dexkit.query.matchers.ClassMatcher
import org.luckypray.dexkit.query.matchers.MethodMatcher
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

/**
 * Поиск целей в dex по ПРИЗНАКАМ, а не по именам: имена классов и методов
 * обфусцируются и меняются в каждой версии, а строки, сигнатуры, вызовы
 * и модификаторы остаются.
 *
 * Возвращаются MethodData: из них получается реальный java.lang.reflect.Method
 * через getMethodInstance(classLoader).
 *
 * Результаты кэшируются на время жизни моста: system_server разбирает свой dex
 * один раз, повторные запросы (hot reload) берут готовый список.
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
     * Методы с заданными типами параметров, которые обращаются к строкам
     * [strings] (в самом методе) и, если задан [invokes], вызывают методы,
     * чьи имена начинаются с него.
     */
    fun findMethods(
        apkPath: String,
        label: String,
        paramTypes: List<String>,
        strings: List<String> = emptyList(),
        invokes: List<String> = emptyList(),
        returnType: String? = null,
        includeAbstract: Boolean = false,
        names: List<String> = emptyList(),
    ): List<Target> {
        val key = buildString {
            append(apkPath).append('|').append(label).append('|')
            append(paramTypes.joinToString(",")).append('|')
            append(strings.joinToString(",")).append('|')
            append(invokes.joinToString(",")).append('|')
            append(returnType).append('|').append(includeAbstract).append('|')
            append(names.joinToString(","))
        }
        synchronized(cache) { cache[key] }?.let { return it }

        val result = DexKitSession.use(apkPath) { bridge ->
            bridge.findMethod(
                FindMethod.create().matcher(
                    MethodMatcher.create().apply {
                        if (paramTypes.isNotEmpty()) paramTypes(paramTypes.toTypedArray())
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
        } ?: emptyList()

        Log.i(TAG, "dex targets [$label]: " + result.size + " of " + result.map { it.key() }.take(20))
        synchronized(cache) { cache[key] = result }
        return result
    }

    /**
     * Классы, в которых есть методы с заданными [paramTypes] и которые
     * используют [strings]: возвращает все не-abstract методы таких классов.
     */
    fun findMethodsInClassesUsingStrings(
        apkPath: String,
        label: String,
        strings: List<String>,
        paramTypes: List<String>,
    ): List<Target> {
        val key = apkPath + '|' + label + '|class|' + strings.joinToString(",") + '|' + paramTypes.joinToString(",")
        synchronized(cache) { cache[key] }?.let { return it }

        val result = DexKitSession.use(apkPath) { bridge ->
            val classes: List<ClassData> = bridge.findClass(
                FindClass.create().matcher(
                    ClassMatcher.create()
                        .usingStrings(strings, StringMatchType.Contains)
                        .methods {
                            add(MethodMatcher.create().paramTypes(paramTypes))
                        }
                )
            )
            classes.flatMap { classData ->
                classData.methods
                    .filter { m -> !Modifier.isAbstract(m.modifiers) && !m.isConstructor }
                    .filter { m -> m.paramTypeNames.map { it.replace('/', '.') } == paramTypes }
                    .map { m -> Target(m, label) }
            }
        } ?: emptyList()

        Log.i(TAG, "dex targets [$label]: " + result.size)
        synchronized(cache) { cache[key] = result }
        return result
    }

    /** Сбрасывает кэш (после обновления APK или hot reload). */
    fun clear() {
        synchronized(cache) { cache.clear() }
    }
}
