package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/**
 * Хуки на проверку сертификатов Cronet (Chromium), которая используется в
 * приложении для сетевых запросов.
 *
 * Класс: android.net.connectivity.org.chromium.net.X509Util (framework-connectivity.jar
 * в APEX com.android.tethering). Ключевой метод: verifyServerCertificates.
 */
object CronetHooks {

    private const val HOOK_ID = "cronet"

    private val CLASSES = arrayOf(
        "android.net.connectivity.org.chromium.net.X509Util",
        "org.chromium.net.X509Util",
    )

    private val METHODS = arrayOf(
        "verifyServerCertificates",
        "verifyChain",
    )

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        for (className in CLASSES) {
            try {
                val clazz = Class.forName(className, false, cl)
                for (method in METHODS) {
                    HookHelpers.hookAll(xposed, clazz, method, HookHelpers.Mode.RETURN_NULL, HOOK_ID)
                }
            } catch (ignored: Throwable) {
            }
        }
    }
}
