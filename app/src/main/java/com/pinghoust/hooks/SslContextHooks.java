package com.pinghoust.hooks;

import java.security.SecureRandom;

import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на SSLContext.
 *
 * getDefault() возвращает контекст, инициализированный «доверяй всему»
 * TrustManager'ом, а setDefault() игнорируется. init() не подменяет
 * TrustManager напрямую: SSLContext.init помечен @CallerSensitive и
 * проверяет пакет вызывающего, из-за чего подмена массива могла бы
 * привести к SecurityException в самом приложении.
 */
public final class SslContextHooks {

    /** TrustManager, принимающий любой сертификат. */
    static final X509TrustManager TRUST_ALL = new X509TrustManager() {
        @Override
        public void checkClientTrusted(java.security.cert.X509Certificate[] chain, String authType) {
        }

        @Override
        public void checkServerTrusted(java.security.cert.X509Certificate[] chain, String authType) {
        }

        @Override
        public java.security.cert.X509Certificate[] getAcceptedIssuers() {
            return new java.security.cert.X509Certificate[0];
        }
    };

    static final TrustManager[] TRUST_ALL_ARRAY = {TRUST_ALL};

    private SslContextHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        try {
            Class<?> clazz = Class.forName("javax.net.ssl.SSLContext", false, cl);

            java.lang.reflect.Method getDefault = clazz.getDeclaredMethod("getDefault");
            getDefault.setAccessible(true);
            xposed.hook(getDefault).intercept(chain -> {
                if (HookUtil.shouldBypass("ssl_context")) {
                    HookUtil.log("ssl_context", "SSLContext#getDefault");
                    SSLContext context = SSLContext.getInstance("TLS");
                    context.init(null, TRUST_ALL_ARRAY, (SecureRandom) null);
                    return context;
                }
                return chain.proceed();
            });

            java.lang.reflect.Method setDefault = clazz.getDeclaredMethod("setDefault", SSLContext.class);
            setDefault.setAccessible(true);
            xposed.hook(setDefault).intercept(chain -> {
                if (HookUtil.shouldBypass("ssl_context")) {
                    HookUtil.log("ssl_context", "SSLContext#setDefault");
                    return null;
                }
                return chain.proceed();
            });
        } catch (Throwable ignored) {
        }
    }
}
