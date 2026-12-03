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

import org.bouncycastle.openpgp.PGPPrivateKey;
import org.bouncycastle.openpgp.PGPPublicKey;

/**
 * A signing (sub)key that has been unlocked with its passphrase. Obtained from
 * {@link PgpService#unlockSigner}; keep it only as long as needed.
 */
public final class UnlockedSigningKey {

    /** Decrypted private key material. */
    final PGPPrivateKey privateKey;
    /** Public part of the signing (sub)key. */
    final PGPPublicKey publicKey;
    /** Fingerprint of the primary key the signing key belongs to. */
    private final String fingerprint;

    /**
     * @param privateKey  decrypted private key
     * @param publicKey   matching public (sub)key
     * @param fingerprint fingerprint of the primary key
     */
    UnlockedSigningKey(PGPPrivateKey privateKey, PGPPublicKey publicKey, String fingerprint) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.fingerprint = fingerprint;
    }

    /**
     * Returns the fingerprint of the primary key that owns this signing key.
     *
     * @return fingerprint of the primary key that owns this signing key
     */
    public String fingerprint() {
        return fingerprint;
    }
}
