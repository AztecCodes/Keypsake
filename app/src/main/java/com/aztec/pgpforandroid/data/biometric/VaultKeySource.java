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
