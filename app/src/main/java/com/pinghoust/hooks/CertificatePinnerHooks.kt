package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/** Хуки на все известные реализации pinning. */
object CertificatePinnerHooks {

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
                for (method in METHODS) {
                    HookHelpers.hookAll(xposed, clazz, method, HookHelpers.Mode.RETURN_NULL, "certificate_pinner")
                }
            } catch (ignored: Throwable) {
            }
        }
    }
}
