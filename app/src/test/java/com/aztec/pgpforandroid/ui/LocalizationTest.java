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
package com.aztec.pgpforandroid.ui;

import static com.aztec.pgpforandroid.ui.TestUtil.idle;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Menu;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.MainActivity;
import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.settings.SettingsRepository;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.qr.QrCodeException;
import com.aztec.pgpforandroid.ui.common.ErrorTexts;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.util.Locale;

/** Translations, error texts and the language/theme settings. */
@RunWith(AndroidJUnit4.class)
public class LocalizationTest {

    private static final String[] LANGUAGES = {"de", "fr", "it", "es"};

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void everyErrorHasATranslatedText() {
        Context en = localized("en");
        for (String lang : LANGUAGES) {
            Context c = localized(lang);
            for (PgpError e : PgpError.values()) {
                String text = ErrorTexts.of(new PgpUserException(e, "X")).resolve(c);
                assertFalse(e + " in " + lang, text.isEmpty());
                if (e != PgpError.ENCRYPTION_FAILED) { // all others differ from English
                    assertNotEquals(e + " not translated to " + lang, ErrorTexts.of(new PgpUserException(e, "X")).resolve(en), text);
                }
            }
            for (QrCodeException.Reason r : QrCodeException.Reason.values()) {
                assertFalse(ErrorTexts.of(new QrCodeException(r)).resolve(c).isEmpty());
            }
        }
    }

    @Test
    public void pluralsWorkInAllLanguages() {
        for (String lang : LANGUAGES) {
            Context c = localized(lang);
            for (int n : new int[]{0, 1, 2, 6, 1_000_000}) {
                c.getResources().getQuantityString(R.plurals.import_done, n, n);
                c.getResources().getQuantityString(R.plurals.qr_hint_multi, n, n);
                c.getResources().getQuantityString(R.plurals.scan_progress, n, 1, n);
            }
        }
        assertEquals("2 Schlüssel importiert", localized("de").getResources().getQuantityString(R.plurals.import_done, 2, 2));
    }

    @Test
    @Config(qualifiers = "de")
    public void uiIsGermanWithGermanLocale() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                idle();
                Menu menu = ((BottomNavigationView) a.findViewById(R.id.bottom_nav)).getMenu();
                assertEquals("Schlüssel", menu.findItem(R.id.nav_keys).getTitle().toString());
                assertEquals("Signieren", menu.findItem(R.id.nav_sign).getTitle().toString());
            });
        }
    }

    @Test
    public void settingsChangeLanguageAndTheme() {
        SettingsRepository settings = PgpApp.container(ApplicationProvider.getApplicationContext()).settings;
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                ((androidx.navigation.fragment.NavHostFragment) a.getSupportFragmentManager()
                        .findFragmentById(R.id.nav_host)).getNavController().navigate(R.id.settings);
                idle();
                settings.setTheme(SettingsRepository.Theme.DARK);
                assertEquals(SettingsRepository.Theme.DARK, settings.getTheme());
                assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode());
                settings.setTheme(SettingsRepository.Theme.SYSTEM);

                settings.setLanguage("fr");
                assertEquals("fr", settings.getLanguage());
                settings.setLanguage("");
                assertEquals("", settings.getLanguage());
            });
        }
        assertEquals("Français", SettingsRepository.nativeName("fr"));
        assertEquals("Deutsch", SettingsRepository.nativeName("de"));
    }
}
