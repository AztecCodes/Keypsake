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
