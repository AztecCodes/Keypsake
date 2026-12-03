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

import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import androidx.annotation.Nullable;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/**
 * Keeps the vault key in the Android Keystore (in secure hardware where available). The key
 * can't be exported, can only be used right after a strong biometric authentication (fingerprint
 * or class 3 face unlock), and becomes permanently unusable when biometrics are added to the
 * device.
 */
public final class KeystoreKeySource implements VaultKeySource {

    private static final String PROVIDER = "AndroidKeyStore";
    /** Kept from the app's former name PGP4Android so existing fingerprint unlocks keep working. */
    private static final String ALIAS = "pgp4android_passphrase_vault";

    /** Creates a new {@code KeystoreKeySource}. */
    public KeystoreKeySource() {
    }

    /** {@inheritDoc} */
    @Nullable
    @Override
    public SecretKey key(boolean create) throws GeneralSecurityException {
        Key existing = keyStore().getKey(ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        if (!create) return null;
        KeyGenParameterSpec.Builder spec = new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= 30) {
            spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        } else {
            setPerUseAuthentication(spec);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
        generator.init(spec.build());
        return generator.generateKey();
    }

    /** {@inheritDoc} */
    @Override
    public void delete() throws GeneralSecurityException {
        KeyStore ks = keyStore();
        if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS);
    }

    /**
     * Requires authentication for every use (Android 8 to 10).
     *
     * @param spec key specification
     */
    @SuppressWarnings("deprecation")
    private static void setPerUseAuthentication(KeyGenParameterSpec.Builder spec) {
        spec.setUserAuthenticationValidityDurationSeconds(-1);
    }

    /**
     * @return the loaded Android key store
     * @throws GeneralSecurityException if it can't be loaded
     */
    private static KeyStore keyStore() throws GeneralSecurityException {
        KeyStore ks = KeyStore.getInstance(PROVIDER);
        try {
            ks.load(null);
        } catch (IOException e) {
            throw new GeneralSecurityException(e);
        }
        return ks;
    }
}
