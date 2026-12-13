package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/** Хук на начало TLS-рукопожатия у SSLSocket. */
object SslSocketHooks {

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        try {
            val clazz = Class.forName("javax.net.ssl.SSLSocket", false, cl)
            val startHandshake = clazz.getDeclaredMethod("startHandshake")
            startHandshake.isAccessible = true
            xposed.hook(startHandshake).intercept { chain ->
                if (HookUtil.shouldBypass("ssl_socket")) {
                    HookUtil.log("ssl_socket", "SSLSocket#startHandshake")
                }
                chain.proceed()
            }
        } catch (ignored: Throwable) {
        }
    }
}
