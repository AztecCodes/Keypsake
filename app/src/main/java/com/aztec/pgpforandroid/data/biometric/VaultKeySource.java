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

import androidx.annotation.Nullable;

import java.security.GeneralSecurityException;

import javax.crypto.SecretKey;

/** Provides the AES key that protects the stored passphrases (see {@link PassphraseVault}). */
public interface VaultKeySource {

    /**
     * Returns the key.
     *
     * @param create create the key if it doesn't exist yet
     * @return the key, or {@code null} if it doesn't exist and {@code create} is false
     * @throws GeneralSecurityException if the key store fails
     */
    @Nullable
    SecretKey key(boolean create) throws GeneralSecurityException;

    /**
     * Deletes the key; passphrases encrypted with it can't be decrypted any more.
     *
     * @throws GeneralSecurityException if the key store fails
     */
    void delete() throws GeneralSecurityException;
}
