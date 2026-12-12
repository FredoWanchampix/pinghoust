package com.pinghoust.hooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на OkHttp 2/3/4: CertificatePinner, ChainCleaner, HostnameVerifier и Builder.
 */
public final class OkHttpHooks {

    private OkHttpHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        // OkHttp 3/4
        hookClass(xposed, cl, "okhttp3.CertificatePinner", "check");
        hookClass(xposed, cl, "okhttp3.internal.tls.CertificateChainCleaner", "clean");
        hookClass(xposed, cl, "okhttp3.internal.tls.CertificatePinner", "check");
        hookClass(xposed, cl, "okhttp3.internal.tls.RealCertificatePinner", "check");
        hookClass(xposed, cl, "okhttp3.internal.tls.BasicCertificateChainCleaner", "clean");
        hookClass(xposed, cl, "okhttp3.OkHttpClient$Builder", "certificatePinner");
        hookClass(xposed, cl, "okhttp3.OkHttpClient$Builder", "hostnameVerifier");
        hookClass(xposed, cl, "okhttp3.OkHttpClient$Builder", "sslSocketFactory");

        // OkHttp 2
        hookClass(xposed, cl, "com.squareup.okhttp.CertificatePinner", "check");
        hookClass(xposed, cl, "com.squareup.okhttp.OkHttpClient$Builder", "certificatePinner");
    }

    private static void hookClass(XposedInterface xposed, ClassLoader cl, String className, String methodName) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            HookHelpers.hookAll(xposed, clazz, methodName, HookHelpers.Mode.RETURN_NULL, null, "okhttp");
        } catch (Throwable ignored) {
        }
    }
}
