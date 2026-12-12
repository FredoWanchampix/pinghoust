package com.pinghoust.hooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на Apache HttpClient (android и legacy boye).
 */
public final class ApacheHttpHooks {

    private ApacheHttpHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        hookVerify(xposed, cl, "org.apache.http.conn.ssl.AbstractVerifier");
        hookVerify(xposed, cl, "ch.boye.httpclientandroidlib.conn.ssl.AbstractVerifier");
        hookCreateSocket(xposed, cl, "org.apache.http.conn.ssl.SSLSocketFactory");
        hookCreateSocket(xposed, cl, "ch.boye.httpclientandroidlib.conn.ssl.SSLSocketFactory");
    }

    private static void hookVerify(XposedInterface xposed, ClassLoader cl, String className) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            HookHelpers.hookAll(xposed, clazz, "verify", HookHelpers.Mode.RETURN_TRUE, null, "apache_http");
        } catch (Throwable ignored) {
        }
    }

    private static void hookCreateSocket(XposedInterface xposed, ClassLoader cl, String className) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            HookHelpers.hookAll(xposed, clazz, "createSocket", HookHelpers.Mode.RETURN_NULL, null, "apache_http");
        } catch (Throwable ignored) {
        }
    }
}
