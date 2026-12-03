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

import static com.aztec.pgpforandroid.ui.TestUtil.idle;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Intent;

import androidx.navigation.fragment.NavHostFragment;
import androidx.preference.Preference;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.MainActivity;
import com.aztec.pgpforandroid.R;

import org.junit.Test;
import org.junit.runner.RunWith;

/** The copyright and license notice and the source code link in Settings › About. */
@RunWith(AndroidJUnit4.class)
public class AboutTest {

    private static SettingsFragment openSettings(MainActivity a) {
        NavHostFragment host = (NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host);
        host.getNavController().navigate(R.id.settings);
        idle();
        return (SettingsFragment) host.getChildFragmentManager().getPrimaryNavigationFragment();
    }

    @Test
    public void showsCopyrightAndLicenseAndOpensLinks() {
        Application app = ApplicationProvider.getApplicationContext();
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                SettingsFragment settings = openSettings(a);
                Preference license = settings.findPreference("license");
                assertNotNull(license);
                assertEquals("Keypsake © 2020–2026 AztecCodes", license.getTitle().toString());
                assertTrue(license.getSummary().toString().contains("GNU General Public License"));
                assertTrue(license.getSummary().toString().contains("NO WARRANTY"));

                license.performClick();
                Intent opened = shadowOf(app).getNextStartedActivity();
                assertEquals(Intent.ACTION_VIEW, opened.getAction());
                assertEquals("https://www.gnu.org/licenses/gpl-3.0.html", opened.getDataString());

                Preference source = settings.findPreference("source");
                assertNotNull(source);
                source.performClick();
                assertEquals("https://github.com/AztecCodes/Keypsake", shadowOf(app).getNextStartedActivity().getDataString());
            });
        }
    }
}
