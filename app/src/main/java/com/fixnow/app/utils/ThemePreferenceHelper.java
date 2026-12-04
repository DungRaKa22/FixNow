package com.fixnow.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Manages user-selected FixNow theme mode (Light / Dark / Follow System)
 * with persistence in SharedPreferences and safe startup application.
 */
public final class ThemePreferenceHelper {

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    private static final String PREFS_NAME = "fixnow_theme_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";

    private ThemePreferenceHelper() {
        // Utility class
    }

    /**
     * Normalizes any persisted or caller-supplied mode integer into a valid FixNow theme mode.
     * Defaults to {@link #MODE_LIGHT} on first install or unknown values.
     */
    public static int normalizeMode(int mode) {
        if (mode == MODE_SYSTEM || mode == MODE_LIGHT || mode == MODE_DARK) {
            return mode;
        }
        return MODE_LIGHT;
    }

    /**
     * Maps FixNow theme mode constants to {@link AppCompatDelegate} night mode constants.
     */
    public static int toAppCompatNightMode(int mode) {
        int normalized = normalizeMode(mode);
        switch (normalized) {
            case MODE_SYSTEM:
                return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            case MODE_DARK:
                return AppCompatDelegate.MODE_NIGHT_YES;
            case MODE_LIGHT:
            default:
                return AppCompatDelegate.MODE_NIGHT_NO;
        }
    }

    /**
     * Returns the saved theme mode. Defaults to {@link #MODE_LIGHT} on first install.
     */
    public static int getSavedMode(Context context) {
        if (context == null) {
            return MODE_LIGHT;
        }
        Context appContext = context.getApplicationContext();
        Context prefContext = appContext != null ? appContext : context;
        SharedPreferences prefs = prefContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (prefs == null) {
            return MODE_LIGHT;
        }
        return normalizeMode(prefs.getInt(KEY_THEME_MODE, MODE_LIGHT));
    }

    /**
     * Persists the selected mode and immediately applies it via {@link AppCompatDelegate}.
     */
    public static void saveAndApplyMode(Context context, int mode) {
        int normalized = normalizeMode(mode);
        if (context != null) {
            Context appContext = context.getApplicationContext();
            Context prefContext = appContext != null ? appContext : context;
            SharedPreferences prefs = prefContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            if (prefs != null) {
                prefs.edit().putInt(KEY_THEME_MODE, normalized).apply();
            }
        }
        AppCompatDelegate.setDefaultNightMode(toAppCompatNightMode(normalized));
    }

    /**
     * Reads the saved theme mode and applies it globally (intended for Application.onCreate).
     */
    public static void applySavedMode(Context context) {
        int savedMode = getSavedMode(context);
        AppCompatDelegate.setDefaultNightMode(toAppCompatNightMode(savedMode));
    }

    /**
     * Returns true when dark UI mode is currently active in the given context configuration.
     */
    public static boolean isDarkModeActive(Context context) {
        if (context == null) {
            return false;
        }
        if (context.getResources() != null && context.getResources().getConfiguration() != null) {
            int nightMask = context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK;
            if (nightMask == Configuration.UI_MODE_NIGHT_YES) {
                return true;
            }
            if (nightMask == Configuration.UI_MODE_NIGHT_NO) {
                return false;
            }
        }
        return getSavedMode(context) == MODE_DARK;
    }
}
