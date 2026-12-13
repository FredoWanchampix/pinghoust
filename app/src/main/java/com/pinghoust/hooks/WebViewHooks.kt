package com.pinghoust.hooks

import android.webkit.SslErrorHandler
import io.github.libxposed.api.XposedInterface

/** Хуки на WebView: SSL-ошибку пропускаем, вызвав proceed() у обработчика. */
object WebViewHooks {

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        try {
            val clazz = Class.forName("android.webkit.WebViewClient", false, cl)
            for (m in clazz.declaredMethods) {
                val name = m.name
                if (name != "onReceivedSslError" && name != "onReceivedError") continue
                m.isAccessible = true
                xposed.hook(m).intercept { chain ->
                    if (HookUtil.shouldBypass("webview")) {
                        HookUtil.log("webview", "WebViewClient#$name")
                        for (arg in chain.args) {
                            if (arg is SslErrorHandler) arg.proceed()
                        }
                        null
                    } else {
                        chain.proceed()
                    }
                }
            }
        } catch (ignored: Throwable) {
        }
    }
}
