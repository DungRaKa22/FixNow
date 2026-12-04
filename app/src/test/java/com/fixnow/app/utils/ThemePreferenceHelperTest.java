package com.fixnow.app.utils;

import androidx.appcompat.app.AppCompatDelegate;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class ThemePreferenceHelperTest {

    @Test
    public void testNormalizeModeAcceptsKnownModesAndFallsBackToLight() {
        assertEquals(ThemePreferenceHelper.MODE_SYSTEM,
                ThemePreferenceHelper.normalizeMode(ThemePreferenceHelper.MODE_SYSTEM));
        assertEquals(ThemePreferenceHelper.MODE_LIGHT,
                ThemePreferenceHelper.normalizeMode(ThemePreferenceHelper.MODE_LIGHT));
        assertEquals(ThemePreferenceHelper.MODE_DARK,
                ThemePreferenceHelper.normalizeMode(ThemePreferenceHelper.MODE_DARK));

        assertEquals(ThemePreferenceHelper.MODE_LIGHT, ThemePreferenceHelper.normalizeMode(-1));
        assertEquals(ThemePreferenceHelper.MODE_LIGHT, ThemePreferenceHelper.normalizeMode(99));
    }

    @Test
    public void testToAppCompatNightModeMapping() {
        assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
                ThemePreferenceHelper.toAppCompatNightMode(ThemePreferenceHelper.MODE_SYSTEM));
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO,
                ThemePreferenceHelper.toAppCompatNightMode(ThemePreferenceHelper.MODE_LIGHT));
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES,
                ThemePreferenceHelper.toAppCompatNightMode(ThemePreferenceHelper.MODE_DARK));
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO,
                ThemePreferenceHelper.toAppCompatNightMode(42));
    }

    @Test
    public void testNullContextDefaultsSafely() {
        assertEquals(ThemePreferenceHelper.MODE_LIGHT, ThemePreferenceHelper.getSavedMode(null));
        assertFalse(ThemePreferenceHelper.isDarkModeActive(null));
    }
}
