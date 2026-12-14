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
                // Только SSL-ошибки: onReceivedError не связан с сертификатами,
                // его глушение скрыло бы от приложения реальные сетевые ошибки.
                if (m.name != "onReceivedSslError") continue
                val methodName = m.name
                m.isAccessible = true
                xposed.hook(m).intercept { chain ->
                    if (HookUtil.shouldBypass("webview")) {
                        HookUtil.log("webview", "WebViewClient#$methodName")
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
