package com.pinghoust.hooks;

import android.webkit.SslErrorHandler;

import io.github.libxposed.api.XposedInterface;

/**
 * Хуки на WebView: SSL-ошибку пропускаем, вызвав proceed() у обработчика.
 */
public final class WebViewHooks {

    private WebViewHooks() {
    }

    public static void install(XposedInterface xposed, ClassLoader cl) {
        try {
            Class<?> clazz = Class.forName("android.webkit.WebViewClient", false, cl);
            for (java.lang.reflect.Method m : clazz.getDeclaredMethods()) {
                String name = m.getName();
                if (!name.equals("onReceivedSslError") && !name.equals("onReceivedError")) {
                    continue;
                }
                m.setAccessible(true);
                xposed.hook(m).intercept(chain -> {
                    if (HookUtil.shouldBypass("webview")) {
                        HookUtil.log("webview", "WebViewClient#" + name);
                        for (Object arg : chain.getArgs()) {
                            if (arg instanceof SslErrorHandler) {
                                ((SslErrorHandler) arg).proceed();
                            }
                        }
                        return null;
                    }
                    return chain.proceed();
                });
            }
        } catch (Throwable ignored) {
        }
    }
}
