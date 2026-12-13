package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/**
 * Хуки на проверку доверия сертификатов.
 *
 * checkServerTrusted бросает исключение, когда цепочка не доверена.
 * Возврат null для void-метода означает «ничего не бросил», то есть проверка
 * считается пройденной для любого сертификата.
 */
object TrustManagerHooks {

    private val CLASSES = arrayOf(
        "com.android.org.conscrypt.TrustManagerImpl",
        "com.android.org.conscrypt.RootTrustManager",
        "com.android.org.conscrypt.Platform\$TrustManagerImpl",
        "android.security.net.config.NetworkSecurityTrustManager",
        "android.security.net.config.PinTrustManager",
        "com.google.android.gms.org.conscrypt.TrustManagerImpl",
        "org.apache.harmony.xnet.provider.jsse.TrustManagerImpl",
    )

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        // Хуки ставятся на конкретные реализации, а не на абстрактные методы
        // интерфейсов X509TrustManager/X509ExtendedTrustManager: libxposed
        // не может хукать abstract-методы.
        for (className in CLASSES) {
            val clazz = HookHelpers.loadClass(cl, className, "trust_manager") ?: continue
            HookHelpers.hookAll(xposed, clazz, "checkServerTrusted", HookHelpers.Mode.RETURN_NULL, "trust_manager")
            HookHelpers.hookAll(xposed, clazz, "checkClientTrusted", HookHelpers.Mode.RETURN_NULL, "trust_manager")
        }
    }
}
