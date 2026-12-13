package com.pinghoust.ui;

import android.content.Context;
import android.content.SharedPreferences;

import com.pinghoust.R;

/**
 * Выбор темы оформления и языка.
 *
 * Тема применяется к текущей активити без перезапуска приложения:
 * MainActivity вызывает applyTheme() заново после изменения.
 */
public final class ThemeManager {

    private static final String PREFS = "pinghoust_ui";
    private static final String KEY_THEME = "theme";
    private static final String KEY_LANG = "language";

    public static final String[] THEME_KEYS = {"dynamic", "blue", "green", "purple"};

    private ThemeManager() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String themeKey(Context context) {
        return prefs(context).getString(KEY_THEME, "dynamic");
    }

    public static void setThemeKey(Context context, String key) {
        prefs(context).edit().putString(KEY_THEME, key).apply();
    }

    /** Язык, выбранный пользователем; по умолчанию - язык системы. */
    public static String language(Context context) {
        String stored = prefs(context).getString(KEY_LANG, null);
        if (stored != null) {
            return stored;
        }
        return java.util.Locale.getDefault().getLanguage();
    }

    /**
     * Меняет язык. Locale меняется для текущего процесса сразу,
     * активити перестраивается локально (recreate), а не через перезапуск приложения.
     */
    public static void setLanguage(Context context, String lang) {
        prefs(context).edit().putString(KEY_LANG, lang).apply();
    }

    public static int themeRes(Context context) {
        switch (themeKey(context)) {
            case "blue":
                return R.style.Theme_PinGhost_Blue;
            case "green":
                return R.style.Theme_PinGhost_Green;
            case "purple":
                return R.style.Theme_PinGhost_Purple;
            case "dynamic":
            default:
                return R.style.Theme_PinGhost;
        }
    }

    public static void applyTheme(android.app.Activity activity) {
        activity.setTheme(themeRes(activity));
    }

    public static String themeLabel(Context context, String key) {
        switch (key) {
            case "blue":
                return context.getString(R.string.theme_blue);
            case "green":
                return context.getString(R.string.theme_green);
            case "purple":
                return context.getString(R.string.theme_purple);
            case "dynamic":
            default:
                return context.getString(R.string.theme_dynamic);
        }
    }
}
