package com.pinghoust;

import android.util.Log;

import com.pinghoust.hooks.ApacheHttpHooks;
import com.pinghoust.hooks.CertificatePinnerHooks;
import com.pinghoust.hooks.ConscryptHooks;
import com.pinghoust.hooks.HostnameVerifierHooks;
import com.pinghoust.hooks.NetworkSecurityConfigHooks;
import com.pinghoust.hooks.OkHttpHooks;
import com.pinghoust.hooks.SslContextHooks;
import com.pinghoust.hooks.SslSocketHooks;
import com.pinghoust.hooks.TrustManagerHooks;
import com.pinghoust.hooks.WebViewHooks;

import io.github.libxposed.api.XposedInterface;

/**
 * Устанавливает все хуки в system_server. Каждый класс хуков сам решает,
 * какие именно методы существуют в этой версии Android (отсутствующие
 * пропускаются без ошибки).
 */
public final class HookInstaller {

    private static final String TAG = "PinGhost";
    private static volatile boolean installed = false;

    private HookInstaller() {
    }

    public static synchronized void install(XposedInterface xposed, ClassLoader classLoader) {
        if (installed) {
            return;
        }
        installed = true;

        TrustManagerHooks.install(xposed, classLoader);
        SslContextHooks.install(xposed, classLoader);
        SslSocketHooks.install(xposed, classLoader);
        HostnameVerifierHooks.install(xposed, classLoader);
        NetworkSecurityConfigHooks.install(xposed, classLoader);
        WebViewHooks.install(xposed, classLoader);
        ConscryptHooks.install(xposed, classLoader);
        OkHttpHooks.install(xposed, classLoader);
        ApacheHttpHooks.install(xposed, classLoader);
        CertificatePinnerHooks.install(xposed, classLoader);

        Log.i(TAG, "all hook groups processed");
    }
}
