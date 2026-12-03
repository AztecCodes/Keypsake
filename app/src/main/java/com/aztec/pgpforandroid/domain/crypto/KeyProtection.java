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

import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.operator.PBESecretKeyDecryptor;
import org.bouncycastle.openpgp.operator.PBESecretKeyEncryptor;
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyDecryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyEncryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider;

import java.security.SecureRandom;

/**
 * How private keys are protected at rest: AES-256 with an iterated and salted SHA-256 S2K.
 * Shared by key generation and passphrase changes so both produce identical protection.
 */
final class KeyProtection {

    /** Encoded S2K iteration count (0xE0 = 16 MiB hashed per unlock). */
    private static final int S2K_COUNT = 0xE0;

    /** Not instantiable. */
    private KeyProtection() {
    }

    /**
     * Creates an encryptor that protects a private key with a passphrase.
     *
     * @param passphrase the passphrase
     * @param random     randomness for the salt and IV
     * @return the encryptor
     * @throws PGPException if the digest is unavailable
     */
    static PBESecretKeyEncryptor encryptor(char[] passphrase, SecureRandom random) throws PGPException {
        return new BcPBESecretKeyEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256,
                new BcPGPDigestCalculatorProvider().get(HashAlgorithmTags.SHA256), S2K_COUNT)
                .setSecureRandom(random)
                .build(passphrase);
    }

    /**
     * Creates a decryptor for a passphrase protected private key (any S2K/cipher).
     *
     * @param passphrase the passphrase
     * @return the decryptor
     * @throws PGPException if building fails
     */
    static PBESecretKeyDecryptor decryptor(char[] passphrase) throws PGPException {
        return new BcPBESecretKeyDecryptorBuilder(new BcPGPDigestCalculatorProvider()).build(passphrase);
    }
}
