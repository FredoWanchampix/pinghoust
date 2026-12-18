package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хук на начало TLS-рукопожатия у SSLSocket.
 *
 * startHandshake находится DexKit по имени и сигнатуре без параметров
 * и пустому типу возврата, а не по жёсткому списку классов.
 *
 * Проверка сертификата выполняется не здесь, а в TrustManager/verifyCertificateChain,
 * поэтому хуки на те методы закрывают её. Этот хук только фиксирует факт начала
 * рукопожатия для приложения-цели (диагностика), результат не подменяет.
 */
object SslSocketHooks {

    private const val HOOK_ID = "ssl_socket"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID,
            paramTypes = emptyList(),
            returnType = "void",
            names = listOf("startHandshake"),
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
