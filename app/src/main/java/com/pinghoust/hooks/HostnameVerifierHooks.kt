package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/** Хуки на проверку имени хоста: verify() всегда true. */
object HostnameVerifierHooks {

    private val CLASSES = arrayOf(
        "com.android.org.conscrypt.ConscryptHostnameVerifier",
        "okhttp3.internal.tls.OkHostnameVerifier",
        "okhttp3.internal.tls.DefaultHostnameVerifier",
        "com.squareup.okhttp.internal.tls.OkHostnameVerifier",
        "com.squareup.okhttp.internal.tls.RealHostnameVerifier",
        "org.apache.harmony.xnet.provider.jsse.HostnameVerifier",
        "com.datatheorem.android.trustkit.pinning.OkHostnameVerifier",
    )

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        // Не javax.net.ssl.HostnameVerifier: это интерфейс, его verify() абстрактный.
        for (className in CLASSES) {
            try {
                val clazz = Class.forName(className, false, cl)
                HookHelpers.hookAll(xposed, clazz, "verify", HookHelpers.Mode.RETURN_TRUE, "hostname_verifier")
            } catch (ignored: Throwable) {
            }
        }

        try {
            val https = Class.forName("javax.net.ssl.HttpsURLConnection", false, cl)
            for (m in https.declaredMethods) {
                if (m.name == "setDefaultHostnameVerifier" || m.name == "setHostnameVerifier") {
                    m.isAccessible = true
                    xposed.hook(m).intercept { chain ->
                        if (HookUtil.shouldBypass("hostname_verifier")) {
                            HookUtil.log("hostname_verifier", "HttpsURLConnection#" + m.name)
                            null
                        } else {
                            chain.proceed()
                        }
                    }
                }
            }
        } catch (ignored: Throwable) {
        }
    }
}
