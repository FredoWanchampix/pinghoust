package com.pinghoust;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Конфигурация модуля.
 *
 * Формат в SharedPreferences (файл "pinghoust_prefs"):
 *   keys    - плоский список строк вида:
 *               "<uid>:<hookId>=1"  - хук включён для приложения
 *               "<uid>:<hookId>=0"  - выключен
 *   target_uids - набор uid приложений, для которых применяются хуки
 *
 * UID, а не имя пакета: у одного пакета может быть несколько uid (профили),
 * а system_server при проверке знает только Binder.getCallingUid().
 */
public final class ConfigStore {

    public static final String PREF_NAME = "pinghoust_prefs";
    public static final String KEY_ENTRIES = "entries";
    public static final String KEY_VERSION = "version";
    public static final String PROVIDER_AUTHORITY = "com.pinghoust.config";
    public static final Uri PROVIDER_URI = Uri.parse("content://" + PROVIDER_AUTHORITY);
    public static final String METHOD_GET_CONFIG = "GET_CONFIG";
    public static final String BUNDLE_ENTRIES = "entries";
    public static final String BUNDLE_VERSION = "version";

    private ConfigStore() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /** uid -> набор включённых hookId */
    public static Set<String> readEntries(Context context) {
        Set<String> raw = prefs(context).getStringSet(KEY_ENTRIES, Collections.emptySet());
        return raw == null ? Collections.emptySet() : new HashSet<>(raw);
    }

    public static void writeEntries(Context context, Set<String> entries) {
        prefs(context).edit().putStringSet(KEY_ENTRIES, entries).apply();
        // Увеличиваем версию, чтобы system_server мог отличить старое от нового.
        prefs(context).edit().putInt(KEY_VERSION, prefs(context).getInt(KEY_VERSION, 0) + 1).apply();
    }

    public static String entry(int uid, String hookId, boolean enabled) {
        return uid + ":" + hookId + "=" + (enabled ? "1" : "0");
    }

    public static int entryUid(String entry) {
        int i = entry.indexOf(':');
        if (i <= 0) {
            return -1;
        }
        try {
            return Integer.parseInt(entry.substring(0, i));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static String entryHook(String entry) {
        int i = entry.indexOf(':');
        int j = entry.indexOf('=');
        if (i < 0 || j <= i) {
            return "";
        }
        return entry.substring(i + 1, j);
    }

    public static boolean entryEnabled(String entry) {
        int j = entry.indexOf('=');
        return j >= 0 && j + 1 < entry.length() && entry.charAt(j + 1) == '1';
    }

    public static Bundle buildBundle(Context context) {
        Bundle bundle = new Bundle();
        bundle.putStringArray(BUNDLE_ENTRIES, readEntries(context).toArray(new String[0]));
        bundle.putInt(BUNDLE_VERSION, prefs(context).getInt(KEY_VERSION, 0));
        return bundle;
    }
}
