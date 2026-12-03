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

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyPermanentlyInvalidatedException;

import androidx.annotation.VisibleForTesting;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Stores key passphrases for biometric unlock, encrypted with AES-256-GCM under a key from a
 * {@link VaultKeySource} (the Android Keystore in the app). Entries live in app-private
 * preferences, one per key fingerprint; they are not backed up.
 *
 * <p>Using the stored passphrases requires an authenticated {@link Cipher}: get one from
 * {@link #encryptCipher()} or {@link #decryptCipher(String)}, let the user authenticate with
 * {@code BiometricPrompt}, then pass the unlocked cipher to {@link #store} or {@link #decrypt}.
 */
public final class PassphraseVault {

    /** The entries can't be used any more (e.g. new fingerprints were enrolled) and were removed. */
    public static final class InvalidatedException extends GeneralSecurityException {
        private static final long serialVersionUID = 1L;

        /**
         * Creates a new {@code InvalidatedException}.
         *
         * @param cause the underlying error, may be {@code null}
         */
        public InvalidatedException(Throwable cause) {
            super(cause);
        }
    }

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int TAG_BITS = 128;

    private final SharedPreferences prefs;
    private VaultKeySource keys;

    /**
     * Creates a new {@code PassphraseVault}.
     *
     * @param context any context
     * @param keys    source of the protecting key
     */
    public PassphraseVault(Context context, VaultKeySource keys) {
        this.prefs = context.getApplicationContext().getSharedPreferences("passphrase_vault", Context.MODE_PRIVATE);
        this.keys = keys;
    }

    /**
     * Replaces the key source; tests use a software key because Robolectric has no Keystore.
     *
     * @param keys the new key source
     */
    @VisibleForTesting
    public void setKeySourceForTesting(VaultKeySource keys) {
        this.keys = keys;
    }

    /**
     * Returns whether a passphrase is stored for a key.
     *
     * @param fingerprint key fingerprint
     * @return {@code true} if biometric unlock is set up for the key
     */
    public boolean has(String fingerprint) {
        return fingerprint != null && prefs.contains(fingerprint);
    }

    /**
     * Returns a cipher for {@link #store}; it must be authenticated before use. Creates the
     * vault key if needed and replaces it if it was invalidated (which removes all entries).
     *
     * @return a cipher initialized for encryption
     * @throws GeneralSecurityException if the key store fails
     */
    public Cipher encryptCipher() throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        try {
            cipher.init(Cipher.ENCRYPT_MODE, keys.key(true));
        } catch (KeyPermanentlyInvalidatedException e) {
            // Thrown by key() or init(), depending on the Keystore implementation.
            clear();
            cipher.init(Cipher.ENCRYPT_MODE, keys.key(true));
        }
        return cipher;
    }

    /**
     * Encrypts and stores a passphrase.
     *
     * @param fingerprint   key fingerprint
     * @param authenticated cipher from {@link #encryptCipher()} after authentication
     * @param passphrase    the verified passphrase (not wiped here)
     * @throws GeneralSecurityException if encryption fails
     */
    public void store(String fingerprint, Cipher authenticated, char[] passphrase) throws GeneralSecurityException {
        byte[] plain = toUtf8(passphrase);
        try {
            byte[] sealed = authenticated.doFinal(plain);
            Base64.Encoder b64 = Base64.getEncoder();
            prefs.edit().putString(fingerprint,
                    b64.encodeToString(authenticated.getIV()) + ":" + b64.encodeToString(sealed)).apply();
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    /**
     * Returns a cipher for {@link #decrypt}; it must be authenticated before use.
     *
     * @param fingerprint key fingerprint with a stored passphrase
     * @return a cipher initialized for decrypting that entry
     * @throws InvalidatedException     if the vault key is gone or was invalidated; all entries
     *                                  were removed
     * @throws GeneralSecurityException if the entry is missing or the key store fails
     */
    public Cipher decryptCipher(String fingerprint) throws GeneralSecurityException {
        byte[][] entry = entry(fingerprint);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        try {
            SecretKey key = keys.key(false);
            if (key == null) {
                clear();
                throw new InvalidatedException(null);
            }
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, entry[0]));
        } catch (KeyPermanentlyInvalidatedException e) {
            // Thrown by key() or init(), depending on the Keystore implementation.
            clear();
            throw new InvalidatedException(e);
        }
        return cipher;
    }

    /**
     * Decrypts a stored passphrase.
     *
     * @param fingerprint   key fingerprint
     * @param authenticated cipher from {@link #decryptCipher(String)} after authentication
     * @return the passphrase; the caller wipes it after use
     * @throws GeneralSecurityException if the entry is missing or was tampered with
     */
    public char[] decrypt(String fingerprint, Cipher authenticated) throws GeneralSecurityException {
        byte[] plain = authenticated.doFinal(entry(fingerprint)[1]);
        try {
            CharBuffer chars = StandardCharsets.UTF_8.decode(ByteBuffer.wrap(plain));
            char[] result = new char[chars.remaining()];
            chars.get(result);
            if (chars.hasArray()) Arrays.fill(chars.array(), '\0');
            return result;
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    /**
     * Removes the stored passphrase of a key (e.g. when it was changed or the key deleted).
     *
     * @param fingerprint key fingerprint
     */
    public void remove(String fingerprint) {
        prefs.edit().remove(fingerprint).apply();
    }

    /** Removes all entries and the vault key. */
    public void clear() {
        prefs.edit().clear().apply();
        try {
            keys.delete();
        } catch (GeneralSecurityException ignored) {
            // The entries are gone, an orphaned key is harmless and replaced on next use.
        }
    }

    /**
     * @param fingerprint key fingerprint
     * @return {IV, ciphertext}
     * @throws GeneralSecurityException if there is no valid entry
     */
    private byte[][] entry(String fingerprint) throws GeneralSecurityException {
        String stored = prefs.getString(fingerprint, null);
        int sep = stored == null ? -1 : stored.indexOf(':');
        if (sep < 0) throw new GeneralSecurityException("No stored passphrase");
        try {
            Base64.Decoder b64 = Base64.getDecoder();
            return new byte[][]{b64.decode(stored.substring(0, sep)), b64.decode(stored.substring(sep + 1))};
        } catch (IllegalArgumentException e) {
            throw new GeneralSecurityException(e);
        }
    }

    /**
     * @param chars characters (not modified)
     * @return their UTF-8 encoding; the caller wipes it
     */
    private static byte[] toUtf8(char[] chars) {
        ByteBuffer buffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(chars));
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        if (buffer.hasArray()) Arrays.fill(buffer.array(), (byte) 0);
        return bytes;
    }
}
