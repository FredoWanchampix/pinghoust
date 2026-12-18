package com.pinghoust

import android.util.Log
import androidx.annotation.NonNull
import androidx.annotation.RequiresApi
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * Точка входа модуля (META-INF/xposed/java_init.list).
 *
 * Работает в двух процессах из объявленной области (scope.list):
 *  - android (system_server): хуки TLS ставятся один раз при старте;
 *  - com.mixagent.ai: ставятся хуки обхода его защитных проверок.
 * В любом другом процессе модуль ничего не делает.
 *
 * Список целевых приложений и переключатели хуков читаются при каждом вызове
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
        Log.i(TAG, "ENTRY onPackageLoaded " + param.packageName + " pid=" + android.os.Process.myPid())
        try {
            when (param.packageName) {
                // Запасной путь для фреймворка: часть версий вызывает onPackageLoaded
                // вместо onSystemServerStarting.
                "android" -> HookInstaller.install(this, param.defaultClassLoader)
                // Процесс Mixium: хуки обхода его защитных проверок.
                "com.mixagent.ai" -> MixiumInstaller.install(this, param.defaultClassLoader)
                else -> return
            }
        } catch (t: Throwable) {
            Log.e(TAG, "install failed for " + param.packageName, t)
        }
    }

    /**
     * Разрешает hot reload: LSPosed выгрузит старые хуки и загрузит новый код
     * без перезагрузки.
     */
    override fun onHotReloading(@NonNull param: XposedModuleInterface.HotReloadingParam): Boolean {
        Log.i(TAG, "ENTRY onHotReloading")
        HookInstaller.unhookAll()
        MixiumInstaller.unhookAll()
        return true
    }

    override fun onHotReloaded(@NonNull param: XposedModuleInterface.HotReloadedParam) {
        Log.i(TAG, "ENTRY onHotReloaded")
        for (handle in param.oldHookHandles) {
            runCatching { handle.unhook() }
        }
        HookInstaller.reset()
        MixiumInstaller.reset()
        try {
            // system_server имеет uid SYSTEM_UID, процесс приложения - свой.
            if (android.os.Process.myUid() == android.os.Process.SYSTEM_UID) {
                HookInstaller.install(this, javaClass.classLoader)
            } else {
                MixiumInstaller.install(this, javaClass.classLoader)
            }
            Log.i(TAG, "hooks reinstalled after reload")
        } catch (t: Throwable) {
            Log.e(TAG, "reinstall failed", t)
        }
    }

    private companion object {
        const val TAG = "PinGhost"
    }
}
