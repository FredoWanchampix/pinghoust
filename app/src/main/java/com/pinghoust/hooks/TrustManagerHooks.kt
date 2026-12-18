package com.pinghoust.hooks

import android.util.Log
import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на проверку доверия сертификатам.
 *
 * Классы и методы НЕ прописаны по именам: DexTargets находит в dex методы,
 * которые принимают цепочку X509Certificate и строку authType (это
 * checkServerTrusted/checkClientTrusted в любой реализации, включая
 * обфусцированную), а также классы, работающие с AndroidCAStore
 * (пользовательское хранилище сертификатов).
 *
 * checkServerTrusted бросает исключение, когда цепочка не доверена.
 * Возврат null для void-метода означает «ничего не бросил», то есть проверка
 * считается пройденной для любого сертификата.
 */
object TrustManagerHooks {

    private const val HOOK_ID = "trust_manager"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles

        // 1. Все реализации проверки цепочки: (X509Certificate[], String).
        val targets = LinkedHashMap<String, DexTargets.Target>()
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID,
            paramTypes = listOf("java.security.cert.X509Certificate[]", "java.lang.String"),
        )) {
            targets[target.key()] = target
        }

        // 2. Методы классов, читающих пользовательское хранилище AndroidCAStore.
        for (target in DexTargets.findMethodsInClassesUsingStrings(
            dexPaths, HOOK_ID + ":ca",
            strings = listOf("AndroidCAStore"),
            paramTypes = listOf("java.security.cert.X509Certificate[]", "java.lang.String"),
        )) {
            targets[target.key()] = target
        }

        Log.i(TAG, "trust targets: " + targets.size + " " + targets.keys.take(20))
        for (target in targets.values) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
            if (handle != null) handles.add(handle)
        }
        return handles
    }

    private const val TAG = "PinGhost"
}
