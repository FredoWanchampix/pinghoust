package com.pinghoust.hooks;

import java.security.cert.X509Certificate;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на проверку доверия сертификатов.
 *
 * checkServerTrusted бросает исключение, когда цепочка не доверена.
 * Мы возвращаем null (для void-метода это «ничего не бросил»), поэтому
 * проверка считается пройденной для любого сертификата.
 */
public final class TrustManagerHooks {

    private TrustManagerHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        // Базовые интерфейсы Java
        hookClass(xposed, cl, "javax.net.ssl.X509TrustManager");
        hookClass(xposed, cl, "javax.net.ssl.X509ExtendedTrustManager");

        // Системные реализации Conscrypt / NetworkSecurityConfig
        hookClass(xposed, cl, "com.android.org.conscrypt.TrustManagerImpl");
        hookClass(xposed, cl, "com.android.org.conscrypt.RootTrustManager");
        hookClass(xposed, cl, "com.android.org.conscrypt.Platform$TrustManagerImpl");
        hookClass(xposed, cl, "android.security.net.config.NetworkSecurityTrustManager");
        hookClass(xposed, cl, "android.security.net.config.PinTrustManager");
        hookClass(xposed, cl, "com.google.android.gms.org.conscrypt.TrustManagerImpl");
        hookClass(xposed, cl, "org.apache.harmony.xnet.provider.jsse.TrustManagerImpl");
    }

    private static void hookClass(XposedInterface xposed, ClassLoader cl, String className) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            HookHelpers.hookAll(xposed, clazz, "checkServerTrusted", HookHelpers.Mode.RETURN_NULL, null, "trust_manager");
            HookHelpers.hookAll(xposed, clazz, "checkClientTrusted", HookHelpers.Mode.RETURN_NULL, null, "trust_manager");
        } catch (Throwable ignored) {
            // класса нет в этой версии Android
        }
    }

    /** Сигнатуры, которые встречаются у TrustManager (для справки). */
    public static final Class<?>[][] SIGNATURES = {
            {X509Certificate[].class, String.class},
            {X509Certificate[].class, String.class, java.net.Socket.class},
            {X509Certificate[].class, String.class, javax.net.ssl.SSLEngine.class}
    };
}
