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

import android.security.keystore.KeyPermanentlyInvalidatedException;

import java.security.GeneralSecurityException;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/** Software stand-in for the Keystore key; can simulate invalidation by new fingerprints. */
public final class SoftKeySource implements VaultKeySource {
    public SecretKey key;
    /** When set, using the existing key fails like an invalidated Keystore key. */
    public boolean invalidated;
    public int deletes;

    @Override
    public SecretKey key(boolean create) throws GeneralSecurityException {
        if (key != null && invalidated) throw new KeyPermanentlyInvalidatedException();
        if (key == null && create) {
            KeyGenerator g = KeyGenerator.getInstance("AES");
            g.init(256);
            key = g.generateKey();
        }
        return key;
    }

    @Override
    public void delete() {
        key = null;
        invalidated = false;
        deletes++;
    }
}
