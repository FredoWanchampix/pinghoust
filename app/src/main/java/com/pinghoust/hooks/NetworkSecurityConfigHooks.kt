package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на конфигурацию безопасности сети:
 *  - NetworkSecurityConfig: разрешение cleartext;
 *  - NetworkSecurityPolicy: разрешение cleartext и отключение Certificate Transparency.
 *
 * Цели находятся DexKit по строкам и сигнатурам внутри dex, а не по именам классов.
 *
 * Пины НЕ чистятся мутацией объекта конфигурации: NetworkSecurityConfig в
 * system_server может быть общим кэшированным объектом, и изменение его полей
 * повлияло бы на всю систему. Пиннинг закрывается хуками на TrustManager
 * (см. TrustManagerHooks).
 */
object NetworkSecurityConfigHooks {

    private const val HOOK_ID_CONFIG = "network_security_config"
    private const val HOOK_ID_POLICY = "network_security_policy"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return

        // NetworkSecurityConfig.isCleartextTrafficPermitted(...)
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID_CONFIG,
            paramTypes = emptyList(),
            strings = listOf("NetworkSecurityConfig"),
            returnType = "boolean",
            names = listOf("isCleartextTrafficPermitted"),
        )) {
            hookBoolean(xposed, cl, target, HOOK_ID_CONFIG, true)
        }

        // NetworkSecurityPolicy.isCleartextTrafficPermitted(...)
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID_POLICY + ":cleartext",
            paramTypes = emptyList(),
            strings = listOf("NetworkSecurityPolicy"),
            returnType = "boolean",
            names = listOf("isCleartextTrafficPermitted"),
        )) {
            hookBoolean(xposed, cl, target, HOOK_ID_POLICY, true)
        }

        // NetworkSecurityPolicy.isCertificateTransparencyVerificationRequired(...)
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID_POLICY + ":ct",
            paramTypes = emptyList(),
            strings = listOf("CertificateTransparency"),
            returnType = "boolean",
            names = listOf("isCertificateTransparencyVerificationRequired"),
        )) {
            hookBoolean(xposed, cl, target, HOOK_ID_POLICY, false)
        }
    }

    private fun hookBoolean(
        xposed: XposedInterface,
        cl: ClassLoader,
        target: DexTargets.Target,
        hookId: String,
        value: Boolean,
    ) {
        val method = try {
            target.method.getMethodInstance(cl)
        } catch (t: Throwable) {
            HookStats.record(HookStats.GLOBAL_UID, hookId, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
            return
        }
        val mode = if (value) HookHelpers.Mode.RETURN_TRUE else HookHelpers.Mode.RETURN_FALSE
        HookHelpers.hook(xposed, method, mode, hookId)
    }
}
