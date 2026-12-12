package com.pinghoust;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/**
 * Точка входа модуля (META-INF/xposed/java_init.list).
 *
 * Работает только в system_server: в других процессах ничего не делает.
 * Хуки ставятся один раз при старте system_server, а список целевых
 * приложений и переключатели хуков читаются при каждом вызове
 * (FrameworkConfig), поэтому изменения из интерфейса применяются сразу.
 */
public final class ModuleMain extends XposedModule {

    private static final String TAG = "PinGhost";

    @Override
    public void onSystemServerStarting(@NonNull XposedModuleInterface.SystemServerStartingParam param) {
        log(Log.INFO, TAG, "system_server starting, installing hooks");
        try {
            HookInstaller.install(this, param.getClassLoader());
            log(Log.INFO, TAG, "hooks installed");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "install failed", t);
        }
    }

    @Override
    @RequiresApi(android.os.Build.VERSION_CODES.Q)
    public void onPackageLoaded(@NonNull XposedModuleInterface.PackageLoadedParam param) {
        if (!param.isFirstPackage()) {
            return;
        }
        // Запасной путь: часть версий фреймворка вызывает onPackageLoaded вместо onSystemServerStarting.
        if (!"android".equals(param.getPackageName())) {
            return;
        }
        try {
            HookInstaller.install(this, param.getDefaultClassLoader());
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "install failed", t);
        }
    }
}
