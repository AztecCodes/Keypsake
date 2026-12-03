/*
 * Keypsake – OpenPGP for Android
 * Copyright (C) 2020-2026 AztecCodes
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. It is distributed WITHOUT ANY WARRANTY; see the
 * LICENSE file for details.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.aztec.pgpforandroid.data.settings;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * User settings: app language, theme and clipboard auto-clear.
 *
 * <p>The language uses AndroidX per-app locales: on Android 13+ it is the same setting as
 * "Settings › Apps › Keypsake › Language"; on older versions AppCompat stores it itself
 * (see the {@code AppLocalesMetadataHolderService} entry in the manifest).
 */
public final class SettingsRepository {

    /** Preference key of the theme setting. */
    public static final String KEY_THEME = "theme";
    /** Preference key of the clipboard auto-clear delay in seconds (stored as a string). */
    public static final String KEY_CLIPBOARD_CLEAR = "clipboard_clear";
    /** Default clipboard auto-clear delay in seconds. */
    public static final int DEFAULT_CLIPBOARD_CLEAR_SECONDS = 60;
    /** Preference key of the language setting (not persisted in SharedPreferences). */
    public static final String KEY_LANGUAGE = "language";

    /** Language tags offered in the settings; the empty tag means "system default". */
    public static final List<String> LANGUAGES =
            Collections.unmodifiableList(Arrays.asList("", "en", "de", "fr", "it", "es"));

    /** Theme options. */
    public enum Theme {
        /** Follow the system's dark mode setting. */
        SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
        /** Always light. */
        LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
        /** Always dark. */
        DARK(AppCompatDelegate.MODE_NIGHT_YES);

        /** Matching AppCompat night mode. */
        final int nightMode;

        /**
         * @param nightMode AppCompat night mode constant
         */
        Theme(int nightMode) {
            this.nightMode = nightMode;
        }
    }

    private final SharedPreferences prefs;

    /**
     * Creates a new {@code SettingsRepository}.
     *
     * @param context any context
     */
    public SettingsRepository(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    /**
     * Returns the chosen language tag (e.g. "de"), or "" for the system language.
     *
     * @return the chosen language tag (e.g. "de"), or "" for the system language
     */
    public String getLanguage() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (locales.isEmpty() || locales.get(0) == null) return "";
        return locales.get(0).getLanguage();
    }

    /**
     * Changes the app language; AppCompat recreates the visible activities.
     *
     * @param tag language tag from {@link #LANGUAGES}, "" for the system language
     */
    public void setLanguage(String tag) {
        AppCompatDelegate.setApplicationLocales(tag == null || tag.isEmpty()
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(tag));
    }

    /**
     * Returns a language's name in that language.
     *
     * @param tag language tag, "" for the system language
     * @return the language's own name, e.g. "Deutsch" (null for the system language)
     */
    public static String nativeName(String tag) {
        if (tag.isEmpty()) return null;
        Locale l = Locale.forLanguageTag(tag);
        String name = l.getDisplayLanguage(l);
        return name.isEmpty() ? tag : name.substring(0, 1).toUpperCase(l) + name.substring(1);
    }

    /**
     * Returns the stored theme, {@link Theme#SYSTEM} by default.
     *
     * @return the stored theme, {@link Theme#SYSTEM} by default
     */
    public Theme getTheme() {
        try {
            return Theme.valueOf(prefs.getString(KEY_THEME, Theme.SYSTEM.name()));
        } catch (IllegalArgumentException e) {
            return Theme.SYSTEM;
        }
    }

    /**
     * Stores and applies a theme.
     *
     * @param theme the new theme
     */
    public void setTheme(Theme theme) {
        prefs.edit().putString(KEY_THEME, theme.name()).apply();
        applyTheme();
    }

    /** Applies the stored theme; called once at app start. */
    public void applyTheme() {
        AppCompatDelegate.setDefaultNightMode(getTheme().nightMode);
    }

    /**
     * Returns after how many seconds copied decrypted text is removed from the clipboard.
     *
     * @return the delay in seconds, 0 for never
     */
    public int getClipboardClearSeconds() {
        try {
            int s = Integer.parseInt(prefs.getString(KEY_CLIPBOARD_CLEAR,
                    String.valueOf(DEFAULT_CLIPBOARD_CLEAR_SECONDS)));
            return Math.max(0, s);
        } catch (NumberFormatException e) {
            return DEFAULT_CLIPBOARD_CLEAR_SECONDS;
        }
    }

    /**
     * Stores the clipboard auto-clear delay.
     *
     * @param seconds delay in seconds, 0 for never
     */
    public void setClipboardClearSeconds(int seconds) {
        prefs.edit().putString(KEY_CLIPBOARD_CLEAR, String.valueOf(Math.max(0, seconds))).apply();
    }
}
