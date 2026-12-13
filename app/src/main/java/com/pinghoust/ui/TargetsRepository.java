package com.pinghoust.ui;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import com.pinghoust.ConfigStore;
import com.pinghoust.HookCatalog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Хранилище и логика работы с целями из интерфейса.
 */
public final class TargetsRepository {

    /** Приложение, которое можно добавить в цели. */
    public static final class AppEntry {
        public final String label;
        public final String packageName;
        public final int uid;
        public final boolean system;

        AppEntry(String label, String packageName, int uid, boolean system) {
            this.label = label;
            this.packageName = packageName;
            this.uid = uid;
            this.system = system;
        }
    }

    /** Состояние цели: какие хуки включены. */
    public static final class TargetState {
        public final int uid;
        public final String packageName;
        public final String label;
        public final Set<String> enabledHooks;

        TargetState(int uid, String packageName, String label, Set<String> enabledHooks) {
            this.uid = uid;
            this.packageName = packageName;
            this.label = label;
            this.enabledHooks = enabledHooks;
        }
    }

    private TargetsRepository() {
    }

    public static List<AppEntry> listInstalledApps(Context context, boolean includeSystem) {
        PackageManager pm = context.getPackageManager();
        List<AppEntry> result = new ArrayList<>();
        for (ApplicationInfo info : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            boolean system = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (system && !includeSystem) {
                continue;
            }
            result.add(new AppEntry(pm.getApplicationLabel(info).toString(), info.packageName, info.uid, system));
        }
        Collections.sort(result, (a, b) -> {
            if (a.system != b.system) {
                return a.system ? 1 : -1;
            }
            return a.label.compareToIgnoreCase(b.label);
        });
        return result;
    }

    public static List<TargetState> readTargets(Context context) {
        Set<String> entries = ConfigStore.readEntries(context);
        PackageManager pm = context.getPackageManager();
        Map<Integer, Set<String>> byUid = new LinkedHashMap<>();
        for (String entry : entries) {
            int uid = ConfigStore.entryUid(entry);
            if (uid < 0 || !ConfigStore.entryEnabled(entry)) {
                continue;
            }
            Set<String> hooks = byUid.get(uid);
            if (hooks == null) {
                hooks = new LinkedHashSet<>();
                byUid.put(uid, hooks);
            }
            hooks.add(ConfigStore.entryHook(entry));
        }
        List<TargetState> result = new ArrayList<>();
        for (Map.Entry<Integer, Set<String>> e : byUid.entrySet()) {
            int uid = e.getKey();
            String[] packages = pm.getPackagesForUid(uid);
            String packageName = packages != null && packages.length > 0 ? packages[0] : "uid " + uid;
            String label = packageName;
            if (packages != null && packages.length > 0) {
                try {
                    label = pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString();
                } catch (PackageManager.NameNotFoundException ignored) {
                }
            }
            result.add(new TargetState(uid, packageName, label, e.getValue()));
        }
        Collections.sort(result, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return result;
    }

    public static void saveTarget(Context context, int uid, Set<String> enabledHooks) {
        Set<String> entries = new LinkedHashSet<>(ConfigStore.readEntries(context));
        entries.removeIf(entry -> ConfigStore.entryUid(entry) == uid);
        for (String hook : HookCatalog.allIds()) {
            entries.add(ConfigStore.entry(uid, hook, enabledHooks.contains(hook)));
        }
        ConfigStore.writeEntries(context, entries);
    }

    public static void removeTarget(Context context, int uid) {
        Set<String> entries = new LinkedHashSet<>(ConfigStore.readEntries(context));
        entries.removeIf(entry -> ConfigStore.entryUid(entry) == uid);
        ConfigStore.writeEntries(context, entries);
    }

    /** Иконка приложения или null, если пакет не найден. */
    public static android.graphics.drawable.Drawable loadIcon(Context context, String packageName) {
        try {
            return context.getPackageManager().getApplicationIcon(packageName);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** Останавливает приложение и запускает заново через root. */
    public static void restartApp(String packageName) {
        try {
            Runtime.getRuntime().exec(new String[]{"su", "-c", "am force-stop " + packageName}).waitFor();
            Runtime.getRuntime().exec(new String[]{"su", "-c", "monkey -p " + packageName + " 1"}).waitFor();
        } catch (Throwable ignored) {
        }
    }
}
