package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/**
 * Хуки на конфигурацию безопасности сети:
 *  - NetworkSecurityConfig: разрешение cleartext;
 *  - NetworkSecurityPolicy: разрешение cleartext и отключение Certificate Transparency.
 *
 * Пины НЕ чистятся мутацией объекта конфигурации: NetworkSecurityConfig в
 * system_server может быть общим кэшированным объектом, и изменение его полей
 * повлияло бы на всю систему. Пиннинг закрывается хуками PinTrustManager и
 * TrustManagerImpl (см. TrustManagerHooks).
 */
object NetworkSecurityConfigHooks {

    private const val HOOK_ID_CONFIG = "network_security_config"
    private const val HOOK_ID_POLICY = "network_security_policy"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        try {
            val clazz = Class.forName("android.security.net.config.NetworkSecurityConfig", false, cl)
            for (m in clazz.declaredMethods) {
                if (m.name != "isCleartextTrafficPermitted") continue
                m.isAccessible = true
                xposed.hook(m).intercept { chain ->
                    if (HookUtil.shouldBypass(HOOK_ID_CONFIG)) {
                        HookUtil.log(HOOK_ID_CONFIG, "NetworkSecurityConfig#isCleartextTrafficPermitted")
                        true
                    } else {
                        chain.proceed()
                    }
                }
            }
        } catch (ignored: Throwable) {
        }

        try {
            val policy = Class.forName("android.security.NetworkSecurityPolicy", false, cl)
            for (m in policy.declaredMethods) {
                when (m.name) {
                    "isCleartextTrafficPermitted" -> {
                        m.isAccessible = true
                        xposed.hook(m).intercept { chain ->
                            if (HookUtil.shouldBypass(HOOK_ID_POLICY)) {
                                HookUtil.log(HOOK_ID_POLICY, "NetworkSecurityPolicy#isCleartextTrafficPermitted")
                                true
                            } else {
                                chain.proceed()
                            }
                        }
                    }
                    "isCertificateTransparencyVerificationRequired" -> {
                        m.isAccessible = true
                        xposed.hook(m).intercept { chain ->
                            if (HookUtil.shouldBypass(HOOK_ID_POLICY)) false else chain.proceed()
                        }
                    }
                }
            }
        } catch (ignored: Throwable) {
        }
    }
}
