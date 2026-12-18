package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface

/**
 * Хуки на проверку имени хоста: verify() всегда true.
 *
 * Имена методов verify во фреймворке стабильны, поэтому DexKit ищет методы
 * именно с этими именами и сигнатурами в dex, а не по жёсткому списку классов.
 * Не javax.net.ssl.HostnameVerifier: это интерфейс, его verify() абстрактный.
 *
 * ВАЖНО: без ограничения по именам матчер задел бы все методы
 * (String) -> boolean во фреймворке и сломал бы system_server.
 */
object HostnameVerifierHooks {

    private const val HOOK_ID = "hostname_verifier"

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID,
            paramTypes = listOf("java.lang.String", "javax.net.ssl.SSLSession"),
            names = listOf("verify"),
        )) {
            hookTarget(xposed, cl, target)
        }
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID + ":host",
            paramTypes = listOf("java.lang.String"),
            returnType = "boolean",
            names = listOf("verify"),
        )) {
            hookTarget(xposed, cl, target)
        }
    }

    private fun hookTarget(xposed: XposedInterface, cl: ClassLoader, target: DexTargets.Target) {
        val method = try {
            target.method.getMethodInstance(cl)
        } catch (t: Throwable) {
            HookStats.record(HookStats.GLOBAL_UID, HOOK_ID, target.key(), HookStats.Status.CLASS_NOT_FOUND, t.message ?: "")
            return
        }
        HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_TRUE, HOOK_ID)
    }
}
