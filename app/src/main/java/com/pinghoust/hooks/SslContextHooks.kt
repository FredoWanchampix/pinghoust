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

    private const val HOOK_ID = "ssl_context"

    /** TrustManager, принимающий любой сертификат. */
    val TRUST_ALL: X509TrustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    val TRUST_ALL_ARRAY: Array<TrustManager> = arrayOf(TRUST_ALL)

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        val clazz = HookHelpers.loadClass(cl, "javax.net.ssl.SSLContext", HOOK_ID) ?: return

        HookHelpers.hook(xposed, clazz, "getDefault", HookHelpers.Mode.RETURN_NULL, HOOK_ID)
        HookHelpers.hook(xposed, clazz, "setDefault", HookHelpers.Mode.RETURN_NULL, HOOK_ID, SSLContext::class.java)

        try {
            val getDefault = clazz.getDeclaredMethod("getDefault")
            getDefault.isAccessible = true
            xposed.hook(getDefault).intercept { chain ->
                if (HookUtil.shouldBypass(HOOK_ID)) {
                    HookUtil.log(HOOK_ID, "SSLContext#getDefault")
                    HookStats.markApplied(HookUtil.callerUid(), HOOK_ID, "SSLContext#getDefault")
                    val context = SSLContext.getInstance("TLS")
                    context.init(null, TRUST_ALL_ARRAY, null as SecureRandom?)
                    context
                } else {
                    chain.proceed()
                }
            }
            HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, HookStats.Status.APPLIED, "SSLContext#getDefault")
        } catch (t: Throwable) {
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, HookStats.Status.HOOK_ERROR,
                "SSLContext#getDefault: " + (t.message ?: t.javaClass.simpleName),
            )
        }
    }
}
