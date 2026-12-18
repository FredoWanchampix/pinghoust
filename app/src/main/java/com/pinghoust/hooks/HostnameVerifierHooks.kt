package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на проверку имени хоста: verify() всегда true.
 *
 * Цели находятся DexKit по ИНТЕРФЕЙСУ: javax.net.ssl.HostnameVerifier
 * реализуют все проверки имени хоста (Conscrypt, OkHttp, TrustKit, ...),
 * и имена классов могут быть любыми. По имени метода отбирать нельзя:
 * verify(String) есть и у проверки подписи (bouncycastle), это ложные цели.
 */
object HostnameVerifierHooks {

    private const val HOOK_ID = "hostname_verifier"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles
        for (target in DexTargets.findMethodsImplementing(
            dexPaths, HOOK_ID,
            interfaceName = "javax.net.ssl.HostnameVerifier",
            names = listOf("verify"),
        )) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_TRUE, HOOK_ID)
            if (handle != null) handles.add(handle)
        }
        return handles
    }
}
