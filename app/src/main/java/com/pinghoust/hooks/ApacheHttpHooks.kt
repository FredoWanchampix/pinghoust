package com.pinghoust.hooks

import io.github.libxposed.api.XposedInterface

/** Хуки на Apache HttpClient (android и legacy boye). */
object ApacheHttpHooks {

    @JvmStatic
    fun install(xposed: XposedInterface, cl: ClassLoader) {
        hookVerify(xposed, cl, "org.apache.http.conn.ssl.AbstractVerifier")
        hookVerify(xposed, cl, "ch.boye.httpclientandroidlib.conn.ssl.AbstractVerifier")
        hookCreateSocket(xposed, cl, "org.apache.http.conn.ssl.SSLSocketFactory")
        hookCreateSocket(xposed, cl, "ch.boye.httpclientandroidlib.conn.ssl.SSLSocketFactory")
    }

    private fun hookVerify(xposed: XposedInterface, cl: ClassLoader, className: String) {
        try {
            val clazz = Class.forName(className, false, cl)
            HookHelpers.hookAll(xposed, clazz, "verify", HookHelpers.Mode.RETURN_TRUE, "apache_http")
        } catch (ignored: Throwable) {
        }
    }

    private fun hookCreateSocket(xposed: XposedInterface, cl: ClassLoader, className: String) {
        try {
            val clazz = Class.forName(className, false, cl)
            HookHelpers.hookAll(xposed, clazz, "createSocket", HookHelpers.Mode.RETURN_NULL, "apache_http")
        } catch (ignored: Throwable) {
        }
    }
}
