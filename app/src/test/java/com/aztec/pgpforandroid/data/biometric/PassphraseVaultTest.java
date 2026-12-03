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
package com.aztec.pgpforandroid.data.biometric;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.security.GeneralSecurityException;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;

/**
 * Storage format and invalidation handling of the vault. A software AES key stands in for the
 * Keystore key (Robolectric has no Android Keystore and no biometric hardware).
 */
@RunWith(AndroidJUnit4.class)
public class PassphraseVaultTest {

    private SoftKeySource keys;
    private PassphraseVault vault;

    @Before
    public void setUp() {
        keys = new SoftKeySource();
        vault = new PassphraseVault(ApplicationProvider.getApplicationContext(), keys);
    }

    private void store(String fp, String passphrase) throws GeneralSecurityException {
        vault.store(fp, vault.encryptCipher(), passphrase.toCharArray());
    }

    @Test
    public void storesAndDecryptsPerKey() throws Exception {
        store("AAAA", "correct horse ✓ Größe");
        store("BBBB", "other");
        assertTrue(vault.has("AAAA"));
        assertFalse(vault.has("CCCC"));
        assertFalse(vault.has(null));
        Cipher c = vault.decryptCipher("AAAA");
        assertArrayEquals("correct horse ✓ Größe".toCharArray(), vault.decrypt("AAAA", c));
        assertArrayEquals("other".toCharArray(), vault.decrypt("BBBB", vault.decryptCipher("BBBB")));

        vault.remove("AAAA");
        assertFalse(vault.has("AAAA"));
        assertTrue(vault.has("BBBB"));
        assertThrows(GeneralSecurityException.class, () -> vault.decryptCipher("AAAA"));
    }

    @Test
    public void entriesAreBoundToTheirKey() throws Exception {
        store("AAAA", "one");
        store("BBBB", "two");
        // Using A's cipher (IV) on B's ciphertext fails the GCM check.
        Cipher forA = vault.decryptCipher("AAAA");
        assertThrows(AEADBadTagException.class, () -> vault.decrypt("BBBB", forA));
    }

    @Test
    public void invalidatedKeyClearsEverything() throws Exception {
        store("AAAA", "one");
        store("BBBB", "two");
        keys.invalidated = true; // e.g. a new fingerprint was enrolled
        assertThrows(PassphraseVault.InvalidatedException.class, () -> vault.decryptCipher("AAAA"));
        assertFalse(vault.has("AAAA"));
        assertFalse(vault.has("BBBB"));
        assertTrue(keys.deletes > 0);

        // Turning it on again creates a fresh key.
        store("AAAA", "again");
        assertArrayEquals("again".toCharArray(), vault.decrypt("AAAA", vault.decryptCipher("AAAA")));
    }

    @Test
    public void missingKeyClearsEntries() throws Exception {
        store("AAAA", "one");
        keys.key = null; // e.g. the key store was reset
        assertThrows(PassphraseVault.InvalidatedException.class, () -> vault.decryptCipher("AAAA"));
        assertFalse(vault.has("AAAA"));
    }
}
