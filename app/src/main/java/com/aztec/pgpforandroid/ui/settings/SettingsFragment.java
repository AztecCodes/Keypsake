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
package com.aztec.pgpforandroid.ui.settings;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.aztec.pgpforandroid.BuildConfig;
import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.settings.SettingsRepository;
import com.aztec.pgpforandroid.ui.common.Snackbars;

import java.util.List;

/**
 * Settings screen: app language, theme, privacy options and the about section (version,
 * donations, copyright and license notice, source code link). Uses the AndroidX Preference library;
 * changes are applied through {@link SettingsRepository}.
 */
public class SettingsFragment extends PreferenceFragmentCompat {

    private static final String KEY_VERSION = "version";
    private static final String KEY_LICENSE = "license";
    private static final String KEY_SOURCE = "source";
    private static final String KEY_DONATE = "donate";

    /** Creates the SettingsFragment; fragments need a public no-argument constructor. */
    public SettingsFragment() {
    }

    /**
     * @param savedInstanceState saved state
     * @param rootKey            preference screen key (unused)
     */
    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        SettingsRepository settings = PgpApp.container(requireContext()).settings;
        // Store preferences in the same file SettingsRepository reads.
        getPreferenceManager().setSharedPreferencesName("settings");
        setPreferencesFromResource(R.xml.preferences, rootKey);
        setUpLanguage(settings);
        setUpTheme(settings);
        Preference version = findPreference(KEY_VERSION);
        if (version != null) version.setSummary(versionName());
        linkTo(KEY_LICENSE, R.string.settings_license_url);
        linkTo(KEY_SOURCE, R.string.settings_source_url);
        setUpDonate();
    }

    /** Opens the donate screen; hidden in builds without donations (Google Play). */
    private void setUpDonate() {
        Preference donate = findPreference(KEY_DONATE);
        if (donate == null) return;
        donate.setVisible(BuildConfig.DONATIONS);
        donate.setOnPreferenceClickListener(p -> {
            NavHostFragment.findNavController(this).navigate(R.id.action_settings_to_donate);
            return true;
        });
    }

    /**
     * Makes a preference open a web page.
     *
     * @param key preference key
     * @param url string resource with the address
     */
    private void linkTo(String key, int url) {
        Preference pref = findPreference(key);
        if (pref == null) return;
        pref.setOnPreferenceClickListener(p -> {
            openLink(getString(url));
            return true;
        });
    }

    /**
     * Opens a web page in the browser. Without a browser the address is copied instead.
     *
     * @param url the address
     */
    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            PgpApp.container(requireContext()).clipboard.copy(url, url, false);
            Snackbars.show(this, getString(R.string.link_open_failed));
        }
    }

    /**
     * Fills the language list with each language's own name and applies changes.
     *
     * @param settings settings repository
     */
    private void setUpLanguage(SettingsRepository settings) {
        ListPreference language = findPreference(SettingsRepository.KEY_LANGUAGE);
        if (language == null) return;
        List<String> tags = SettingsRepository.LANGUAGES;
        CharSequence[] names = new CharSequence[tags.size()];
        for (int i = 0; i < tags.size(); i++) {
            String name = SettingsRepository.nativeName(tags.get(i));
            names[i] = name != null ? name : getString(R.string.settings_language_system);
        }
        language.setEntries(names);
        language.setEntryValues(tags.toArray(new CharSequence[0]));
        String current = settings.getLanguage();
        language.setValue(tags.contains(current) ? current : "");
        language.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        language.setOnPreferenceChangeListener((pref, value) -> {
            settings.setLanguage((String) value); // recreates the activity in the new language
            return true;
        });
    }

    /**
     * Shows the stored theme and applies changes immediately.
     *
     * @param settings settings repository
     */
    private void setUpTheme(SettingsRepository settings) {
        ListPreference theme = findPreference(SettingsRepository.KEY_THEME);
        if (theme == null) return;
        theme.setValue(settings.getTheme().name());
        theme.setOnPreferenceChangeListener((pref, value) -> {
            settings.setTheme(SettingsRepository.Theme.valueOf((String) value));
            return true;
        });
    }

    /**
     * @return the app's version name, e.g. "2.1"
     */
    private String versionName() {
        try {
            PackageInfo info = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0);
            return info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }
}
