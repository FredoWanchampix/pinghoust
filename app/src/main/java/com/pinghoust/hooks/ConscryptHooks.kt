package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/** Хуки на низкоуровневые проверки Conscrypt. */
object ConscryptHooks {

    private val CLASSES = arrayOf(
        "com.android.org.conscrypt.OpenSSLSocketImpl",
        "com.android.org.conscrypt.OpenSSLEngineSocketImpl",
        "com.android.org.conscrypt.ConscryptFileDescriptorSocket",
        "com.android.org.conscrypt.EngineSocket",
        "com.android.org.conscrypt.NativeCrypto",
        "com.android.org.conscrypt.TrustManagerImpl",
        "com.google.android.gms.org.conscrypt.TrustManagerImpl",
    )

    private val METHODS = arrayOf(
        "verifyCertificateChain", "SSL_verify_cert_chain",
        "checkTrustedRecursive", "checkTrusted", "getTrustedChainForCertificate",
    )

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        for (className in CLASSES) {
            try {
                val clazz = Class.forName(className, false, cl)
                for (method in METHODS) {
                    HookHelpers.hookAll(xposed, clazz, method, HookHelpers.Mode.RETURN_NULL, "conscrypt")
                }
            } catch (ignored: Throwable) {
            }
        }
    }
}
