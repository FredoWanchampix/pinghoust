package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на низкоуровневые проверки Conscrypt.
 *
 * Цели находятся DexKit по признакам, а не по именам классов:
 *  - методы, вызывающие verifyCertificateChain (проверка цепочки);
 *  - методы с параметром цепочки сертификатов, обращающиеся к строкам Conscrypt.
 */
object ConscryptHooks {

    private const val HOOK_ID = "conscrypt"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return

        // 1. Методы, вызывающие проверку цепочки.
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":chain",
            paramTypes = emptyList(),
            invokes = listOf("verifyCertificateChain", "checkTrustedRecursive", "checkTrusted"),
        )) {
            hookTarget(xposed, cl, target)
        }

        // 2. Методы, принимающие цепочку сертификатов и трогающие строки Conscrypt.
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":trusted",
            paramTypes = listOf("java.security.cert.X509Certificate[]", "java.lang.String"),
            strings = listOf("OpenSSL", "NativeCrypto", "TrustManagerImpl", "getTrustedChainForCertificate"),
        )) {
            hookTarget(xposed, cl, target)
        }
    }

    private fun hookTarget(
        xposed: XposedInterface,
        cl: ClassLoader,
        target: DexTargets.Target,
    ) {
        val method = try {
            target.method.getMethodInstance(cl)
        } catch (t: Throwable) {
            HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
            return
        }
        HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
    }
}
