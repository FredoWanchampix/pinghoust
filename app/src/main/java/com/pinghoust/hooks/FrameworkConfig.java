package com.pinghoust.hooks;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Чтение конфигурации внутри system_server.
 *
 * Порядок источников:
 *  1. ContentProvider модуля (content://com.pinghoust.config);
 *  2. SharedPreferences модуля напрямую (XML-файл в data-папке модуля);
 *  3. пусто - хуки не включаются.
 *
 * Значения кэшируются и перечитываются не чаще раза в 2 секунды,
 * поэтому переключение галочки в интерфейсе подхватывается без перезапуска.
 */
public final class FrameworkConfig {

    private static final String TAG = "PinGhost";
    private static final long RELOAD_INTERVAL_MS = 2000L;

    public static final String PROVIDER_AUTHORITY = "com.pinghoust.config";
    public static final Uri PROVIDER_URI = Uri.parse("content://" + PROVIDER_AUTHORITY);
    public static final String METHOD_GET_CONFIG = "GET_CONFIG";
    public static final String BUNDLE_ENTRIES = "entries";
    public static final String BUNDLE_VERSION = "version";

    private static final String[] PREFS_PATHS = {
            "/data/user/0/com.pinghoust/shared_prefs/pinghoust_prefs.xml",
            "/data/data/com.pinghoust/shared_prefs/pinghoust_prefs.xml"
    };

    private static volatile Snapshot cache = Snapshot.EMPTY;
    private static volatile long lastLoad = 0L;

    private FrameworkConfig() {
    }

    public static final class Snapshot {
        static final Snapshot EMPTY = new Snapshot(Collections.emptyMap(), -1);

        /** uid -> набор включённых hookId */
        final Map<Integer, Set<String>> enabled;
        final int version;

        Snapshot(Map<Integer, Set<String>> enabled, int version) {
            this.enabled = enabled;
            this.version = version;
        }

        /** Хук включён, если для uid есть запись и она не равна явному "0". */
        boolean isEnabled(int uid, String hookId) {
            Set<String> set = enabled.get(uid);
            return set != null && set.contains(hookId);
        }

        public int getVersion() {
            return version;
        }
    }

    public static boolean isEnabled(int uid, String hookId) {
        reloadIfStale();
        return cache.isEnabled(uid, hookId);
    }

    public static Snapshot current() {
        reloadIfStale();
        return cache;
    }

    private static void reloadIfStale() {
        long now = System.currentTimeMillis();
        if (now - lastLoad < RELOAD_INTERVAL_MS) {
            return;
        }
        lastLoad = now;
        try {
            Snapshot snapshot = load();
            if (snapshot != null) {
                cache = snapshot;
            }
        } catch (Throwable t) {
            Log.w(TAG, "reload failed: " + t.getMessage());
        }
    }

    private static Snapshot load() {
        Snapshot viaProvider = loadViaProvider();
        if (viaProvider != null) {
            return viaProvider;
        }
        return loadViaPrefs();
    }

    private static Snapshot loadViaProvider() {
        try {
            Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
            Object thread = activityThreadClass.getMethod("currentActivityThread").invoke(null);
            if (thread == null) {
                return null;
            }
            Context context = (Context) activityThreadClass.getMethod("getSystemContext").invoke(thread);
            if (context == null) {
                return null;
            }
            Bundle bundle = context.getContentResolver().call(PROVIDER_URI, METHOD_GET_CONFIG, null, null);
            if (bundle == null) {
                return null;
            }
            String[] entries = bundle.getStringArray(BUNDLE_ENTRIES);
            int version = bundle.getInt(BUNDLE_VERSION, -1);
            return parse(entries, version);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Snapshot loadViaPrefs() {
        for (String path : PREFS_PATHS) {
            try {
                File file = new File(path);
                if (!file.exists()) {
                    continue;
                }
                String content = readText(file);
                Map<Integer, Set<String>> enabled = new HashMap<>();
                for (String entry : extractStringArray(content, "entries")) {
                    apply(enabled, entry);
                }
                return new Snapshot(enabled, extractInt(content, "version"));
            } catch (Throwable ignored) {
                // пробуем следующий путь
            }
        }
        return null;
    }

    private static Snapshot parse(String[] entries, int version) {
        Map<Integer, Set<String>> enabled = new HashMap<>();
        if (entries != null) {
            for (String entry : entries) {
                apply(enabled, entry);
            }
        }
        return new Snapshot(enabled, version);
    }

    /** Разбирает запись "<uid>:<hookId>=1". */
    private static void apply(Map<Integer, Set<String>> enabled, String entry) {
        if (entry == null) {
            return;
        }
        int colon = entry.indexOf(':');
        int eq = entry.indexOf('=');
        if (colon <= 0 || eq <= colon) {
            return;
        }
        try {
            int uid = Integer.parseInt(entry.substring(0, colon));
            String hook = entry.substring(colon + 1, eq);
            boolean on = eq + 1 < entry.length() && entry.charAt(eq + 1) == '1';
            if (on) {
                enabled.computeIfAbsent(uid, k -> new HashSet<>()).add(hook);
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private static String readText(File file) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FileInputStream in = new FileInputStream(file);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        } finally {
            in.close();
        }
        return out.toString("UTF-8");
    }

    private static Set<String> extractStringArray(String xml, String name) {
        Set<String> result = new HashSet<>();
        String open = "<set name=\"" + name + "\">";
        int start = xml.indexOf(open);
        if (start < 0) {
            return result;
        }
        int end = xml.indexOf("</set>", start);
        if (end < 0) {
            return result;
        }
        String block = xml.substring(start + open.length(), end);
        int pos = 0;
        while (true) {
            int itemStart = block.indexOf("<string>", pos);
            if (itemStart < 0) {
                break;
            }
            int itemEnd = block.indexOf("</string>", itemStart);
            if (itemEnd < 0) {
                break;
            }
            result.add(unescape(block.substring(itemStart + "<string>".length(), itemEnd)));
            pos = itemEnd + "</string>".length();
        }
        return result;
    }

    private static int extractInt(String xml, String name) {
        String marker = "<int name=\"" + name + "\" value=\"";
        int start = xml.indexOf(marker);
        if (start < 0) {
            return -1;
        }
        int end = xml.indexOf('"', start + marker.length());
        if (end < 0) {
            return -1;
        }
        try {
            return Integer.parseInt(xml.substring(start + marker.length(), end));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String unescape(String s) {
        return s.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&amp;", "&");
    }
}
