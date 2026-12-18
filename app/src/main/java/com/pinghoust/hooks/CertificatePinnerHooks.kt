package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Modifier

/**
 * Хуки на реализации pinning.
 *
 * Поиск через DexKit по именам методов (они стабильны в публичных библиотеках)
 * и сигнатурам в dex. Для абстрактных интерфейсов (например, CertPinManager)
 * прямой хук невозможен: libxposed хукает только исполняемые методы. В этом
 * случае модуль проверяет, покрыт ли вызов хуком TrustManagerHooks, и
 * записывает доказательство: COVERED или NOT_COVERED.
 */
object CertificatePinnerHooks {

    private const val HOOK_ID = "certificate_pinner"
    private const val TRUST_HOOK_ID = "trust_manager"

    /** Описание покрывающего хука из TrustManagerHooks (для текста доказательства). */
    private const val COVERING_METHOD = "checkServerTrusted из TrustManagerHooks (DexKit)"

    private val METHODS = listOf(
        "isChainValid", "checkChainPinning", "check", "verify",
        "checkServerTrusted", "pinTrustedCertificatePublicKey",
    )

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader): List<Any> {
        val handles = ArrayList<Any>()
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return handles
        for (target in DexTargets.findMethods(
            dexPaths, HOOK_ID,
            paramTypes = emptyList(),
            names = METHODS,
        )) {
            val method = try {
                target.method.getMethodInstance(cl)
            } catch (t: Throwable) {
                continue
            }
            val handle = HookHelpers.hook(xposed, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
            if (handle != null) handles.add(handle)
        }

        // Абстрактные интерфейсы: доказательство покрытия через TrustManagerHooks.
        val abstractTargets = DexTargets.findMethods(
            dexPaths, HOOK_ID + ":abstract",
            paramTypes = emptyList(),
            includeAbstract = true,
            names = METHODS,
        )
        val byClass = abstractTargets.filter { Modifier.isAbstract(it.method.modifiers) }.groupBy { it.method.className }
        for ((className, targets) in byClass) {
            reportCoverage(className, targets.joinToString(", ") { it.method.name })
        }
        return handles
    }

    /**
     * Для абстрактного интерфейса: если хук TrustManagerHooks применён,
     * записывает COVERED, иначе NOT_COVERED.
     */
    private fun reportCoverage(className: String, methodNames: String) {
        val coveringApplied = HookStats.hasAppliedMember(HookStats.GLOBAL_UID, TRUST_HOOK_ID)
        val member = className + "#" + methodNames
        if (coveringApplied) {
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, member, HookStats.Status.COVERED,
                "покрыт хуком " + COVERING_METHOD,
            )
        } else {
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, member, HookStats.Status.NOT_COVERED,
                "абстрактный метод, покрывающий хук " + COVERING_METHOD + " не применён",
            )
        }
    }
}
