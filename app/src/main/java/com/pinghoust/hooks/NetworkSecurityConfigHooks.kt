package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на конфигурацию безопасности сети:
 *  - NetworkSecurityConfig: разрешение cleartext;
 *  - NetworkSecurityPolicy: разрешение cleartext и отключение Certificate Transparency.
 *
 * Цели находятся DexKit по ИМЕНИ метода и сигнатуре, без требования строк
 * внутри тела: имена методов фреймворка стабильны, а строки с именем своего
 * класса метод может не содержать (NetworkSecurityConfig#isCleartextTrafficPermitted
 * строки "NetworkSecurityConfig" в теле не имеет).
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
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles

        // NetworkSecurityConfig.isCleartextTrafficPermitted(...)
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID_CONFIG,
            returnType = "boolean",
            names = listOf("isCleartextTrafficPermitted"),
        )) {
            hookBoolean(xposed, cl, target, HOOK_ID_CONFIG, true, handles)
        }

        // NetworkSecurityPolicy.isCleartextTrafficPermitted(...)
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID_POLICY + ":cleartext",
            returnType = "boolean",
            names = listOf("isCleartextTrafficPermitted"),
        )) {
            hookBoolean(xposed, cl, target, HOOK_ID_POLICY, true, handles)
        }

        // NetworkSecurityPolicy.isCertificateTransparencyVerificationRequired(...)
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID_POLICY + ":ct",
            returnType = "boolean",
            names = listOf("isCertificateTransparencyVerificationRequired"),
        )) {
            hookBoolean(xposed, cl, target, HOOK_ID_POLICY, false, handles)
        }
        return handles
    }

    private fun hookBoolean(
        xposed: XposedInterface,
        cl: ClassLoader,
        target: DexTargets.Target,
        hookId: String,
        value: Boolean,
        handles: MutableList<Any>,
    ) {
        val method = try {
            target.method.getMethodInstance(cl)
        } catch (t: Throwable) {
            HookStats.record(HookStats.GLOBAL_UID, hookId, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
            return
        }
        val mode = if (value) HookHelpers.Mode.RETURN_TRUE else HookHelpers.Mode.RETURN_FALSE
        val handle = HookHelpers.hook(xposed, method, mode, hookId)
        if (handle != null) handles.add(handle)
    }
}
