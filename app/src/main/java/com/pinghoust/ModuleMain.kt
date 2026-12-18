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
 * Поддерживает hot reload (API 102): перед выгрузкой старые хуки снимаются
 * (HookInstaller.unhookAll), иначе они остаются в системе дважды.
 */
class ModuleMain : XposedModule() {

    override fun onSystemServerStarting(@NonNull param: XposedModuleInterface.SystemServerStartingParam) {
        Log.i(TAG, "ENTRY onSystemServerStarting pid=" + android.os.Process.myPid())
        try {
            HookInstaller.install(this, param.classLoader)
            Log.i(TAG, "hooks installed")
        } catch (t: Throwable) {
            Log.e(TAG, "install failed", t)
        }
    }

    @RequiresApi(android.os.Build.VERSION_CODES.Q)
    override fun onPackageLoaded(@NonNull param: XposedModuleInterface.PackageLoadedParam) {
        if (!param.isFirstPackage) return
        // Запасной путь: часть версий фреймворка вызывает onPackageLoaded вместо onSystemServerStarting.
        if (param.packageName != "android") return
        Log.i(TAG, "ENTRY onPackageLoaded pid=" + android.os.Process.myPid())
        try {
            HookInstaller.install(this, param.defaultClassLoader)
        } catch (t: Throwable) {
            Log.e(TAG, "install failed", t)
        }
    }

    /**
     * Разрешает hot reload: LSPosed выгрузит старые хуки и загрузит новый код
     * без перезагрузки.
     */
    override fun onHotReloading(@NonNull param: XposedModuleInterface.HotReloadingParam): Boolean {
        Log.i(TAG, "ENTRY onHotReloading")
        HookInstaller.unhookAll()
        return true
    }

    override fun onHotReloaded(@NonNull param: XposedModuleInterface.HotReloadedParam) {
        Log.i(TAG, "ENTRY onHotReloaded")
        for (handle in param.oldHookHandles) {
            runCatching { handle.unhook() }
        }
        HookInstaller.reset()
        try {
            HookInstaller.install(this, javaClass.classLoader)
            Log.i(TAG, "hooks reinstalled after reload")
        } catch (t: Throwable) {
            Log.e(TAG, "reinstall failed", t)
        }
    }

    private companion object {
        const val TAG = "PinGhost"
    }
}
