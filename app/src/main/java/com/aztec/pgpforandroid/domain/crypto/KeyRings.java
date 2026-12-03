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
package com.aztec.pgpforandroid.domain.crypto;

import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;

import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPPrivateKey;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.util.encoders.Hex;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** Small helpers for working with key rings. */
public final class KeyRings {

    /** Not instantiable. */
    private KeyRings() {
    }

    /**
     * Computes a key's fingerprint as hex.
     *
     * @param key a primary key
     * @return its fingerprint as upper-case hex
     */
    public static String fingerprintOf(PGPPublicKey key) {
        return Hex.toHexString(key.getFingerprint()).toUpperCase(Locale.ROOT);
    }

    /**
     * Normalizes user input / formatted fingerprints for comparison.
     *
     * @param fingerprint fingerprint, possibly with spaces or lower case
     * @return upper-case hex without spaces
     */
    public static String normalize(String fingerprint) {
        return fingerprint.replace(" ", "").toUpperCase(Locale.ROOT);
    }

    /**
     * Extracts the public keys contained in a secret key ring.
     *
     * @param secret secret key ring
     * @return the matching public key ring
     */
    public static PGPPublicKeyRing publicRingOf(PGPSecretKeyRing secret) {
        List<PGPPublicKey> keys = new ArrayList<>();
        for (Iterator<PGPPublicKey> it = secret.getPublicKeys(); it.hasNext(); ) {
            keys.add(it.next());
        }
        return new PGPPublicKeyRing(keys);
    }

    /**
     * Copy of the ring without third-party certifications, i.e. only what is needed to use the
     * key. Keeps QR codes as small as possible.
     *
     * @param ring public key ring
     * @return reduced copy
     */
    public static PGPPublicKeyRing stripThirdPartySignatures(PGPPublicKeyRing ring) {
        long primaryId = ring.getPublicKey().getKeyID();
        List<PGPPublicKey> out = new ArrayList<>();
        for (PGPPublicKey key : ring) {
            PGPPublicKey copy = key;
            for (Iterator<PGPSignature> it = key.getSignatures(); it.hasNext(); ) {
                PGPSignature sig = it.next();
                if (sig.getKeyID() != primaryId && sig.getKeyID() != key.getKeyID()) {
                    PGPPublicKey stripped = PGPPublicKey.removeCertification(copy, sig);
                    if (stripped != null) copy = stripped;
                }
            }
            out.add(copy);
        }
        return new PGPPublicKeyRing(out);
    }

    /**
     * Decrypts a secret key with its passphrase.
     *
     * @param key        the secret key
     * @param passphrase the passphrase
     * @return the usable private key
     * @throws PgpUserException {@link PgpError#STUB_KEY} if the private part is not on this device,
     *                          {@link PgpError#WRONG_PASSPHRASE} if the passphrase is wrong
     */
    public static PGPPrivateKey unlock(PGPSecretKey key, char[] passphrase) throws PgpUserException {
        if (key.isPrivateKeyEmpty()) throw new PgpUserException(PgpError.STUB_KEY);
        try {
            PGPPrivateKey priv = key.extractPrivateKey(KeyProtection.decryptor(passphrase));
            if (priv == null) throw new PgpUserException(PgpError.WRONG_PASSPHRASE);
            return priv;
        } catch (PGPException | IllegalArgumentException e) {
            throw new PgpUserException(PgpError.WRONG_PASSPHRASE, e);
        }
    }
}
