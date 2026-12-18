package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Хуки на SSLContext: getDefault() отдаёт «доверяй всему» контекст,
 * setDefault() игнорируется.
 *
 * Методы находятся DexKit по имени и сигнатуре внутри dex, а не по жёсткому
 * списку классов.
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
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles

        // getDefault(): вернуть контекст «доверяй всему».
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":default",
            paramTypes = emptyList(),
            returnType = "javax.net.ssl.SSLContext",
            names = listOf("getDefault"),
        )) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
            if (handle != null) handles.add(handle)
        }

        // setDefault(SSLContext): игнорировать.
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":setdefault",
            paramTypes = listOf("javax.net.ssl.SSLContext"),
            names = listOf("setDefault"),
        )) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
            if (handle != null) handles.add(handle)
        }
        return handles
    }
}
