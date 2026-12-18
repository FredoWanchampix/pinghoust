package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/**
 * Хуки на OkHttp 2/3/4: CertificatePinner, ChainCleaner, HostnameVerifier и Builder.
 *
 * ВАЖНО: OkHttp лежит в APK приложений, а не в dex system_server, поэтому
 * DexKit в system_server его не находит. Исключение из правила «поиск через
 * DexKit»: имена OkHttp стабильны и не обфусцируются в публичной библиотеке.
 * Перехват возможен только если класс уже загружен в system_server
 * (например приложение встроило OkHttp в общий процесс).
 */
object OkHttpHooks {

    private val CLASSES = mapOf(
        "okhttp3.CertificatePinner" to "check",
        "okhttp3.internal.tls.CertificateChainCleaner" to "clean",
        "okhttp3.internal.tls.CertificatePinner" to "check",
        "okhttp3.internal.tls.RealCertificatePinner" to "check",
        "okhttp3.internal.tls.BasicCertificateChainCleaner" to "clean",
        "okhttp3.OkHttpClient\$Builder" to "certificatePinner",
        "okhttp3.OkHttpClient\$Builder" to "hostnameVerifier",
        "okhttp3.OkHttpClient\$Builder" to "sslSocketFactory",
        "com.squareup.okhttp.CertificatePinner" to "check",
        "com.squareup.okhttp.OkHttpClient\$Builder" to "certificatePinner",
    )

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        for ((className, method) in CLASSES) {
            try {
                val clazz = Class.forName(className, false, cl)
                HookHelpers.hookAll(xposed, clazz, method, HookHelpers.Mode.RETURN_NULL, "okhttp")
            } catch (ignored: Throwable) {
            }
        }
    }
}
