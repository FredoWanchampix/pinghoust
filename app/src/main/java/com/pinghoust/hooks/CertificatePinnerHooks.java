package com.pinghoust.hooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на все известные реализации pinning.
 */
public final class CertificatePinnerHooks {

    private CertificatePinnerHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        String[] classes = {
                "com.android.org.conscrypt.CertPinManager",
                "com.commonsware.cwac.netsecurity.conscrypt.CertPinManager",
                "com.datatheorem.android.trustkit.pinning.PinningTrustManager",
                "com.datatheorem.android.trustkit.pinning.TrustKitImpl",
                "com.appcelerator.https.PinningTrustManager",
                "appcelerator.https.PinningTrustManager",
                "com.appmattus.certificatetransparency.internal.verifier.CertificateTransparencyTrustManager",
                "com.worklight.wlclient.api.WLClient",
                "com.worklight.wlclient.certificatepinning.HostNameVerifierWithCertificatePinning"
        };
        String[] methods = {"isChainValid", "checkChainPinning", "check", "verify",
                "checkServerTrusted", "pinTrustedCertificatePublicKey"};
        for (String className : classes) {
            try {
                Class<?> clazz = Class.forName(className, false, cl);
                for (String method : methods) {
                    HookHelpers.hookAll(xposed, clazz, method, HookHelpers.Mode.RETURN_NULL, null, "certificate_pinner");
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
