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
package com.aztec.pgpforandroid.data.clipboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.data.settings.SettingsRepository;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Duration;

/** Auto-clearing of copied decrypted text. */
@RunWith(AndroidJUnit4.class)
public class ClipboardRepositoryTest {

    private SettingsRepository settings;
    private ClipboardRepository clipboard;
    private ClipboardManager system;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        settings = new SettingsRepository(context);
        clipboard = new ClipboardRepository(context, settings);
        system = context.getSystemService(ClipboardManager.class);
    }

    private static void advance(int seconds) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds));
    }

    @Test
    public void sensitiveTextIsClearedAfterTheDefaultDelay() {
        assertEquals(60, clipboard.copy("PGP", "decrypted secret", true));
        advance(59);
        assertEquals("decrypted secret", clipboard.read());
        advance(2);
        assertNull(clipboard.read());
        assertFalse(clipboard.isClearPending());
    }

    @Test
    public void somethingCopiedLaterIsKept() {
        clipboard.copy("PGP", "decrypted secret", true);
        system.setPrimaryClip(ClipData.newPlainText("other", "copied elsewhere"));
        advance(61);
        assertEquals("copied elsewhere", clipboard.read());
    }

    @Test
    public void publicTextAndDisabledSettingAreNotCleared() {
        assertEquals(0, clipboard.copy("PGP", "-----BEGIN PGP MESSAGE-----", false));
        advance(600);
        assertEquals("-----BEGIN PGP MESSAGE-----", clipboard.read());

        settings.setClipboardClearSeconds(0);
        assertEquals(0, clipboard.copy("PGP", "decrypted secret", true));
        advance(600);
        assertEquals("decrypted secret", clipboard.read());
    }

    @Test
    public void configuredDelayIsUsedAndANewCopyRestartsTheTimer() {
        settings.setClipboardClearSeconds(30);
        clipboard.copy("PGP", "first", true);
        advance(20);
        clipboard.copy("PGP", "second", true);
        advance(20);
        assertEquals("second", clipboard.read());
        advance(11);
        assertNull(clipboard.read());
    }
}
