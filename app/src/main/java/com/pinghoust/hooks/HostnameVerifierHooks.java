package com.pinghoust.hooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на проверку имени хоста: verify() всегда true.
 */
public final class HostnameVerifierHooks {

    private HostnameVerifierHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        hookVerify(xposed, cl, "javax.net.ssl.HostnameVerifier");
        hookVerify(xposed, cl, "com.android.org.conscrypt.ConscryptHostnameVerifier");
        hookVerify(xposed, cl, "okhttp3.internal.tls.OkHostnameVerifier");
        hookVerify(xposed, cl, "okhttp3.internal.tls.DefaultHostnameVerifier");
        hookVerify(xposed, cl, "com.squareup.okhttp.internal.tls.OkHostnameVerifier");
        hookVerify(xposed, cl, "com.squareup.okhttp.internal.tls.RealHostnameVerifier");
        hookVerify(xposed, cl, "org.apache.harmony.xnet.provider.jsse.HostnameVerifier");
        hookVerify(xposed, cl, "com.datatheorem.android.trustkit.pinning.OkHostnameVerifier");

        try {
            Class<?> https = Class.forName("javax.net.ssl.HttpsURLConnection", false, cl);
            for (java.lang.reflect.Method m : https.getDeclaredMethods()) {
                if (m.getName().equals("setDefaultHostnameVerifier") || m.getName().equals("setHostnameVerifier")) {
                    m.setAccessible(true);
                    xposed.hook(m).intercept(chain -> {
                        if (HookUtil.shouldBypass("hostname_verifier")) {
                            HookUtil.log("hostname_verifier", "HttpsURLConnection#" + m.getName());
                            return null;
                        }
                        return chain.proceed();
                    });
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void hookVerify(XposedInterface xposed, ClassLoader cl, String className) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            HookHelpers.hookAll(xposed, clazz, "verify", HookHelpers.Mode.RETURN_TRUE, null, "hostname_verifier");
        } catch (Throwable ignored) {
        }
    }
}
