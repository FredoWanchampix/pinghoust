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
 *
 * Поддерживает hot reload (API 102): после установки нового APK LSPosed
 * загружает новую версию в system_server без перезагрузки устройства.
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

    /**
     * Разрешает hot reload: LSPosed выгрузит старые хуки и загрузит новый код
     * без перезагрузки. Состояние (файл статистики) передаём через saved state.
     */
    override fun onHotReloading(@NonNull param: XposedModuleInterface.HotReloadingParam): Boolean {
        log(Log.INFO, TAG, "hot reloading")
        HookInstaller.reset()
        return true
    }

    override fun onHotReloaded(@NonNull param: XposedModuleInterface.HotReloadedParam) {
        log(Log.INFO, TAG, "hot reloaded, reinstalling hooks")
        for (handle in param.oldHookHandles) {
            runCatching { handle.unhook() }
        }
        try {
            HookInstaller.install(this, javaClass.classLoader)
            log(Log.INFO, TAG, "hooks reinstalled after reload")
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "reinstall failed", t)
        }
    }

    private companion object {
        const val TAG = "PinGhost"
    }
}
