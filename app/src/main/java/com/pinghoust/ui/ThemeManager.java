package com.pinghoust.ui;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.pinghoust.R;

import java.util.Locale;

/**
 * Выбор темы оформления и языка.
 *
 * Темы: Material 3 Expressive с динамическими цветами (Android 12+),
 * синяя, зелёная и фиолетовая. Язык: русский или английский.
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

    public static String language(Context context) {
        return prefs(context).getString(KEY_LANG, "ru");
    }

    public static void setLanguage(Context context, String lang) {
        prefs(context).edit().putString(KEY_LANG, lang).apply();
        AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags("en".equals(lang) ? "en" : "ru"));
    }

    /** Стиль темы для createConfigurationContext/applyTheme. */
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

    /** Применяет сохранённую тему к активити. */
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
