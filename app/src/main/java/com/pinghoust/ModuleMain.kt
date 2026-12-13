package com.pinghoust

import android.util.Log
import androidx.annotation.NonNull
import androidx.annotation.RequiresApi
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Точка входа модуля (META-INF/xposed/java_init.list).
 *
 * Работает только в system_server: в других процессах ничего не делает.
 * Хуки ставятся один раз при старте system_server, а список целевых
 * приложений и переключатели хуков читаются при каждом вызове
 * (FrameworkConfig), поэтому изменения из интерфейса применяются сразу.
 */
class ModuleMain : XposedModule() {

    override fun onSystemServerStarting(@NonNull param: XposedModuleInterface.SystemServerStartingParam) {
        log(Log.INFO, TAG, "system_server starting, installing hooks")
        try {
            HookInstaller.install(this, param.classLoader)
            log(Log.INFO, TAG, "hooks installed")
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "install failed", t)
        }
    }

    @RequiresApi(android.os.Build.VERSION_CODES.Q)
    override fun onPackageLoaded(@NonNull param: XposedModuleInterface.PackageLoadedParam) {
        if (!param.isFirstPackage) return
        // Запасной путь: часть версий фреймворка вызывает onPackageLoaded вместо onSystemServerStarting.
        if (param.packageName != "android") return
        try {
            HookInstaller.install(this, param.defaultClassLoader)
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "install failed", t)
        }
    }

    private companion object {
        const val TAG = "PinGhost"
    }
}
