package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Modifier

/**
 * Хуки на известные реализации pinning.
 *
 * Для абстрактных интерфейсов (например, CertPinManager) прямой хук невозможен:
 * libxposed хукает только исполняемые методы. В этом случае модуль проверяет,
 * покрыт ли вызов хуком на вызывающем классе (TrustManagerImpl вызывает
 * checkChainPinning), и записывает доказательство: COVERED с именем метода
 * или NOT_COVERED, если покрывающего хука нет.
 */
object CertificatePinnerHooks {

    private const val HOOK_ID = "certificate_pinner"
    private const val TRUST_HOOK_ID = "trust_manager"

    /** Метод TrustManagerImpl, вызывающий CertPinManager.checkChainPinning. */
    private const val COVERING_METHOD = "com.android.org.conscrypt.TrustManagerImpl#checkServerTrusted"

    private val CLASSES = arrayOf(
        "com.android.org.conscrypt.CertPinManager",
        "com.commonsware.cwac.netsecurity.conscrypt.CertPinManager",
        "com.datatheorem.android.trustkit.pinning.PinningTrustManager",
        "com.datatheorem.android.trustkit.pinning.TrustKitImpl",
        "com.appcelerator.https.PinningTrustManager",
        "appcelerator.https.PinningTrustManager",
        "com.appmattus.certificatetransparency.internal.verifier.CertificateTransparencyTrustManager",
        "com.worklight.wlclient.api.WLClient",
        "com.worklight.wlclient.certificatepinning.HostNameVerifierWithCertificatePinning",
    )

    private val METHODS = arrayOf(
        "isChainValid", "checkChainPinning", "check", "verify",
        "checkServerTrusted", "pinTrustedCertificatePublicKey",
    )

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        for (className in CLASSES) {
            try {
                val clazz = Class.forName(className, false, cl)
                if (clazz.isInterface) {
                    // Интерфейс: хукать нечего. Проверяем, есть ли покрытие через вызывающий класс.
                    reportCoverage(clazz, className)
                    continue
                }
                for (method in METHODS) {
                    HookHelpers.hookAll(xposed, clazz, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
                }
            } catch (ignored: Throwable) {
            }
        }
    }

    /**
     * Для абстрактного интерфейса: ищет конкретный метод в TrustManagerImpl,
     * который вызывает его методы. Если такой хук применён, записывает COVERED.
     */
    private fun reportCoverage(clazz: Class<*>, className: String) {
        val abstractMethods = clazz.declaredMethods.filter { Modifier.isAbstract(it.modifiers) }
        if (abstractMethods.isEmpty()) {
            return
        }
        val methodNames = abstractMethods.joinToString(", ") { it.name }
        // Проверяем, что установлен именно хук на метод TrustManagerImpl,
        // который вызывает checkChainPinning (checkServerTrusted).
        val coveringApplied = HookStats.isApplied(HookStats.GLOBAL_UID, TRUST_HOOK_ID, COVERING_METHOD)
        val member = className + "#" + methodNames
        if (coveringApplied) {
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, member, HookStats.Status.COVERED,
                "покрыт хуком " + COVERING_METHOD + " (вызывает checkChainPinning)",
            )
        } else {
            HookStats.record(
                HookStats.GLOBAL_UID, HOOK_ID, member, HookStats.Status.NOT_COVERED,
                "абстрактный метод, покрывающий хук " + COVERING_METHOD + " не применён",
            )
        }
    }
}
