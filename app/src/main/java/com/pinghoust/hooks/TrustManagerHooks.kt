package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на проверку доверия сертификатам.
 *
 * Классы и методы НЕ прописаны по именам: DexTargets находит в dex
 * system_server методы, которые принимают цепочку X509Certificate и строку
 * и обращаются к строкам доверия сертификатам. Имена обфусцируются,
 * а строки и сигнатуры остаются.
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
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID,
            paramTypes = listOf("java.security.cert.X509Certificate[]", "java.lang.String"),
            strings = listOf(
                "X509TrustManager", "TrustManagerImpl", "checkServerTrusted",
                "verifyCertificateChain", "AndroidCAStore",
            ),
        )) {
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
}
