package com.pinghoust.hooks

import com.pinghoust.dex.DexTargets
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Modifier

/**
 * Хуки на реализации pinning.
 *
 * Конкретные реализации pinning перехватываются через TrustManagerHooks:
 * checkServerTrusted и проверки цепочки уже захуканы им, а повторный хук на
 * тот же метод недопустим (двойной интерсептор). Эта группа только
 * доказывает покрытие абстрактных интерфейсов (например, CertPinManager):
 * libxposed хукает лишь исполняемые методы, поэтому записывается
 * COVERED или NOT_COVERED с причиной.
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
        val dexPaths = HookHelpers.dexPathsOf(cl)
        if (dexPaths.isEmpty()) return emptyList()

        // Абстрактные методы: доказательство покрытия через TrustManagerHooks.
        val abstractTargets = DexTargets.findMethods(
            dexPaths, HOOK_ID + ":abstract",
            paramTypes = emptyList(),
            includeAbstract = true,
            names = METHODS,
        )
        val byClass = abstractTargets
            .filter { Modifier.isAbstract(it.method.modifiers) }
            .groupBy { it.method.className }
        for ((className, targets) in byClass) {
            reportCoverage(className, targets.joinToString(", ") { it.method.name })
        }
        return emptyList()
    }

    /** Для абстрактного интерфейса: COVERED, если хук TrustManagerHooks применён, иначе NOT_COVERED. */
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
