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

import com.aztec.pgpforandroid.domain.model.KeyType;

import org.bouncycastle.bcpg.CompressionAlgorithmTags;
import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags;
import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.bcpg.sig.Features;
import org.bouncycastle.bcpg.sig.KeyFlags;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.generators.RSAKeyPairGenerator;
import org.bouncycastle.crypto.generators.X25519KeyPairGenerator;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.RSAKeyGenerationParameters;
import org.bouncycastle.crypto.params.X25519KeyGenerationParameters;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPKeyPair;
import org.bouncycastle.openpgp.PGPKeyRingGenerator;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator;
import org.bouncycastle.openpgp.operator.PBESecretKeyEncryptor;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider;
import org.bouncycastle.openpgp.operator.bc.BcPGPKeyPair;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Date;

/**
 * Generates OpenPGP v4 keys: a certification+signing primary key and an encryption subkey, both
 * protected with the passphrase (AES-256, iterated and salted SHA-256 S2K).
 */
public final class KeyGenerator {

    private static final int[] PREFERRED_SYMMETRIC = {
            SymmetricKeyAlgorithmTags.AES_256, SymmetricKeyAlgorithmTags.AES_192,
            SymmetricKeyAlgorithmTags.AES_128};
    private static final int[] PREFERRED_HASH = {
            HashAlgorithmTags.SHA512, HashAlgorithmTags.SHA384, HashAlgorithmTags.SHA256,
            HashAlgorithmTags.SHA224};
    private static final int[] PREFERRED_COMPRESSION = {
            CompressionAlgorithmTags.ZLIB, CompressionAlgorithmTags.BZIP2,
            CompressionAlgorithmTags.ZIP, CompressionAlgorithmTags.UNCOMPRESSED};

    private final SecureRandom random;

    /** Creates a generator using a new {@link SecureRandom}. */
    public KeyGenerator() {
        this(new SecureRandom());
    }

    /**
     * Creates a new {@code KeyGenerator}.
     *
     * @param random randomness source (injectable for tests)
     */
    public KeyGenerator(SecureRandom random) {
        this.random = random;
    }

    /**
     * Generates a new key.
     *
     * @param userId          user ID, e.g. {@code "Jane <jane@example.org>"}
     * @param passphrase      passphrase protecting the private keys
     * @param type            key algorithm
     * @param validitySeconds key lifetime in seconds, 0 for a key that never expires
     * @return the new secret key ring
     * @throws PGPException if Bouncy Castle fails
     */
    public PGPSecretKeyRing generate(String userId, char[] passphrase, KeyType type, long validitySeconds)
            throws PGPException {
        // OpenPGP timestamps have second precision.
        Date now = new Date((System.currentTimeMillis() / 1000L) * 1000L);
        PGPKeyPair primary;
        PGPKeyPair encryption;
        if (type == KeyType.ED25519) {
            primary = ed25519(now);
            encryption = x25519(now);
        } else {
            primary = new BcPGPKeyPair(PublicKeyPacket.VERSION_4,
                    PublicKeyAlgorithmTags.RSA_GENERAL, rsa(type.rsaBits()), now);
            encryption = new BcPGPKeyPair(PublicKeyPacket.VERSION_4,
                    PublicKeyAlgorithmTags.RSA_GENERAL, rsa(type.rsaBits()), now);
        }

        PGPSignatureSubpacketGenerator primaryAttrs = new PGPSignatureSubpacketGenerator();
        primaryAttrs.setKeyFlags(true, KeyFlags.CERTIFY_OTHER | KeyFlags.SIGN_DATA);
        primaryAttrs.setPreferredSymmetricAlgorithms(false, PREFERRED_SYMMETRIC);
        primaryAttrs.setPreferredHashAlgorithms(false, PREFERRED_HASH);
        primaryAttrs.setPreferredCompressionAlgorithms(false, PREFERRED_COMPRESSION);
        primaryAttrs.setFeature(false, Features.FEATURE_MODIFICATION_DETECTION);
        primaryAttrs.setPrimaryUserID(false, true);
        if (validitySeconds > 0) primaryAttrs.setKeyExpirationTime(false, validitySeconds);

        PGPSignatureSubpacketGenerator subAttrs = new PGPSignatureSubpacketGenerator();
        subAttrs.setKeyFlags(true, KeyFlags.ENCRYPT_COMMS | KeyFlags.ENCRYPT_STORAGE);
        if (validitySeconds > 0) subAttrs.setKeyExpirationTime(false, validitySeconds);

        BcPGPDigestCalculatorProvider digests = new BcPGPDigestCalculatorProvider();
        PBESecretKeyEncryptor protector = KeyProtection.encryptor(passphrase, random);

        PGPKeyRingGenerator generator = new PGPKeyRingGenerator(
                PGPSignature.POSITIVE_CERTIFICATION, primary, userId, digests.get(HashAlgorithmTags.SHA1),
                primaryAttrs.generate(), null,
                new BcPGPContentSignerBuilder(primary.getPublicKey().getAlgorithm(), HashAlgorithmTags.SHA512),
                protector);
        generator.addSubKey(encryption, subAttrs.generate(), null);
        return generator.generateSecretKeyRing();
    }

    /**
     * @param now creation time
     * @return a new Ed25519 key pair in legacy EdDSA (v4, GnuPG compatible) format
     * @throws PGPException if conversion fails
     */
    private PGPKeyPair ed25519(Date now) throws PGPException {
        Ed25519KeyPairGenerator gen = new Ed25519KeyPairGenerator();
        gen.init(new Ed25519KeyGenerationParameters(random));
        return new BcPGPKeyPair(PublicKeyPacket.VERSION_4, PublicKeyAlgorithmTags.EDDSA_LEGACY,
                gen.generateKeyPair(), now);
    }

    /**
     * @param now creation time
     * @return a new Curve25519 ECDH key pair (v4, GnuPG compatible)
     * @throws PGPException if conversion fails
     */
    private PGPKeyPair x25519(Date now) throws PGPException {
        X25519KeyPairGenerator gen = new X25519KeyPairGenerator();
        gen.init(new X25519KeyGenerationParameters(random));
        return new BcPGPKeyPair(PublicKeyPacket.VERSION_4, PublicKeyAlgorithmTags.ECDH,
                gen.generateKeyPair(), now);
    }

    /**
     * @param bits modulus size
     * @return a new RSA key pair with public exponent 65537
     */
    private AsymmetricCipherKeyPair rsa(int bits) {
        RSAKeyPairGenerator gen = new RSAKeyPairGenerator();
        gen.init(new RSAKeyGenerationParameters(BigInteger.valueOf(0x10001), random, bits, 80));
        return gen.generateKeyPair();
    }
}
