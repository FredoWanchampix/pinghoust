package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/**
 * Хук на начало TLS-рукопожатия у SSLSocket.
 *
 * Проверка сертификата выполняется не здесь, а в TrustManager/verifyCertificateChain,
 * поэтому хуки на те методы закрывают её. Этот хук только фиксирует факт начала
 * рукопожатия для приложения-цели (диагностика), результат не подменяет.
 */
object SslSocketHooks {

    private const val HOOK_ID = "ssl_socket"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        try {
            val clazz = Class.forName("javax.net.ssl.SSLSocket", false, cl)
            val startHandshake = clazz.getDeclaredMethod("startHandshake")
            startHandshake.isAccessible = true
            xposed.hook(startHandshake).intercept { chain ->
                if (HookUtil.shouldBypass(HOOK_ID)) {
                    HookUtil.log(HOOK_ID, "SSLSocket#startHandshake")
                    HookStats.markApplied(
                        HookUtil.callerUid(), HOOK_ID, "javax.net.ssl.SSLSocket#startHandshake", "",
                    )
                }
                chain.proceed()
            }
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, "javax.net.ssl.SSLSocket#startHandshake",
                HookStats.Status.APPLIED, "",
            )
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, "javax.net.ssl.SSLSocket#startHandshake",
                HookStats.Status.METHOD_NOT_FOUND, t.message ?: t.javaClass.simpleName,
            )
        }
    }
}
