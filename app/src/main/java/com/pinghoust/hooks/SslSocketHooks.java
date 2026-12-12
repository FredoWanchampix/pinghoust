package com.pinghoust.hooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Хук на начало TLS-рукопожатия у SSLSocket.
 */
public final class SslSocketHooks {

    private SslSocketHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        try {
            Class<?> clazz = Class.forName("javax.net.ssl.SSLSocket", false, cl);
            java.lang.reflect.Method startHandshake = clazz.getDeclaredMethod("startHandshake");
            startHandshake.setAccessible(true);
            xposed.hook(startHandshake).intercept(chain -> {
                if (HookUtil.shouldBypass("ssl_socket")) {
                    HookUtil.log("ssl_socket", "SSLSocket#startHandshake");
                }
                return chain.proceed();
            });
        } catch (Throwable ignored) {
        }
    }
}
