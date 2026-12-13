package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Хуки на SSLContext: getDefault() отдаёт «доверяй всему» контекст,
 * setDefault() игнорируется.
 *
 * init() не подменяется: метод помечен @CallerSensitive и проверяет пакет
 * вызывающего, подмена массива TrustManager могла бы дать SecurityException.
 */
object SslContextHooks {

    /** TrustManager, принимающий любой сертификат. */
    val TRUST_ALL: X509TrustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    val TRUST_ALL_ARRAY: Array<TrustManager> = arrayOf(TRUST_ALL)

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        try {
            val clazz = Class.forName("javax.net.ssl.SSLContext", false, cl)

            val getDefault = clazz.getDeclaredMethod("getDefault")
            getDefault.isAccessible = true
            xposed.hook(getDefault).intercept { chain ->
                if (HookUtil.shouldBypass("ssl_context")) {
                    HookUtil.log("ssl_context", "SSLContext#getDefault")
                    val context = SSLContext.getInstance("TLS")
                    context.init(null, TRUST_ALL_ARRAY, null as SecureRandom?)
                    context
                } else {
                    chain.proceed()
                }
            }

            val setDefault = clazz.getDeclaredMethod("setDefault", SSLContext::class.java)
            setDefault.isAccessible = true
            xposed.hook(setDefault).intercept { chain ->
                if (HookUtil.shouldBypass("ssl_context")) null else chain.proceed()
            }
        } catch (ignored: Throwable) {
        }
    }
}
