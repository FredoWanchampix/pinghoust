package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface
import java.util.Locale

/**
 * Хуки на конфигурацию безопасности сети:
 *  - NetworkSecurityConfig: чистка пин-наборов;
 *  - NetworkSecurityPolicy: разрешение cleartext и отключение Certificate Transparency.
 */
object NetworkSecurityConfigHooks {

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        try {
            val clazz = Class.forName("android.security.net.config.NetworkSecurityConfig", false, cl)
            for (m in clazz.declaredMethods) {
                val name = m.name
                if (name == "getConfigForHostname" || name == "isCleartextTrafficPermitted") {
                    m.isAccessible = true
                    xposed.hook(m).intercept { chain ->
                        val result = chain.proceed()
                        if (HookUtil.shouldBypass("network_security_config") && result != null) {
                            HookUtil.log("network_security_config", "NetworkSecurityConfig#$name")
                            clearPins(result)
                        }
                        result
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
                            if (HookUtil.shouldBypass("network_security_policy")) {
                                HookUtil.log("network_security_policy", "NetworkSecurityPolicy#isCleartextTrafficPermitted")
                                true
                            } else {
                                chain.proceed()
                            }
                        }
                    }
                    "isCertificateTransparencyVerificationRequired" -> {
                        m.isAccessible = true
                        xposed.hook(m).intercept { chain ->
                            if (HookUtil.shouldBypass("network_security_policy")) false else chain.proceed()
                        }
                    }
                }
            }
        } catch (ignored: Throwable) {
        }
    }

    /**
     * Обнуляет наборы пинов у объекта конфигурации. Поля меняются между
     * версиями Android, поэтому перебираем все коллекции и мапы с «pin» в имени.
     */
    private fun clearPins(config: Any) {
        try {
            for (field in config.javaClass.declaredFields) {
                field.isAccessible = true
                val value = field.get(config) ?: continue
                val fieldName = field.name.lowercase(Locale.US)
                if (!fieldName.contains("pin")) continue
                when (value) {
                    is MutableCollection<*> -> value.clear()
                    is MutableMap<*, *> -> value.clear()
                }
            }
        } catch (ignored: Throwable) {
        }
    }
}
