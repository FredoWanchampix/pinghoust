package com.pinghoust.hooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на низкоуровневые проверки Conscrypt.
 */
public final class ConscryptHooks {

    private ConscryptHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        String[] classes = {
                "com.android.org.conscrypt.OpenSSLSocketImpl",
                "com.android.org.conscrypt.OpenSSLEngineSocketImpl",
                "com.android.org.conscrypt.ConscryptFileDescriptorSocket",
                "com.android.org.conscrypt.EngineSocket",
                "com.android.org.conscrypt.NativeCrypto",
                "com.android.org.conscrypt.TrustManagerImpl",
                "com.google.android.gms.org.conscrypt.TrustManagerImpl"
        };
        String[] methods = {"verifyCertificateChain", "SSL_verify_cert_chain",
                "checkTrustedRecursive", "checkTrusted", "getTrustedChainForCertificate"};
        for (String className : classes) {
            try {
                Class<?> clazz = Class.forName(className, false, cl);
                for (String method : methods) {
                    HookHelpers.hookAll(xposed, clazz, method, HookHelpers.Mode.RETURN_NULL, null, "conscrypt");
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
