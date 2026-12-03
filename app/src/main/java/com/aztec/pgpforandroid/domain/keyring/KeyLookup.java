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
package com.aztec.pgpforandroid.domain.keyring;

import com.aztec.pgpforandroid.domain.model.PgpUserException;

import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKeyRing;

import java.io.IOException;

/**
 * Read access to the keyring, as needed by the crypto services. Implemented by the data layer
 * ({@code data.keyring.KeyRepository}), so the domain layer does not depend on how keys are stored.
 */
public interface KeyLookup {

    /**
     * Looks up the public key ring of a key.
     *
     * @param fingerprint primary key fingerprint (hex, spaces allowed)
     * @return the public key ring
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException {@link com.aztec.pgpforandroid.domain.model.PgpError#KEY_NOT_FOUND}
     */
    PGPPublicKeyRing publicRing(String fingerprint) throws IOException, PgpUserException;

    /**
     * Looks up the private key ring of a key.
     *
     * @param fingerprint primary key fingerprint (hex, spaces allowed)
     * @return the secret key ring
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException {@link com.aztec.pgpforandroid.domain.model.PgpError#NO_SECRET_KEY}
     */
    PGPSecretKeyRing secretRing(String fingerprint) throws IOException, PgpUserException;

    /**
     * Finds the public key ring that contains a (sub)key.
     *
     * @param keyId 64-bit ID of a primary key or subkey
     * @return the public key ring containing that key, or {@code null}
     * @throws IOException if the keyring can't be read
     */
    PGPPublicKeyRing publicRingForKeyId(long keyId) throws IOException;

    /**
     * Finds the private key ring that contains a (sub)key.
     *
     * @param keyId 64-bit ID of a primary key or subkey
     * @return the secret key ring containing that key, or {@code null}
     * @throws IOException if the keyring can't be read
     */
    PGPSecretKeyRing secretRingForKeyId(long keyId) throws IOException;
}
