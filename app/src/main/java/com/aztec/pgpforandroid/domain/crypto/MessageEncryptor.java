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

import com.aztec.pgpforandroid.domain.keyring.KeyLookup;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;

import org.bouncycastle.bcpg.CompressionAlgorithmTags;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.openpgp.PGPCompressedDataGenerator;
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPLiteralData;
import org.bouncycastle.openpgp.PGPLiteralDataGenerator;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureGenerator;
import org.bouncycastle.openpgp.operator.bc.BcPGPDataEncryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyKeyEncryptionMethodGenerator;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Encrypts (and optionally signs) data for one or more recipients. Always uses AES-256 with an
 * integrity check (MDC) for maximum compatibility with GnuPG. Data is streamed, so any size works.
 */
public final class MessageEncryptor {

    private final KeyLookup keys;
    private final SignatureCreator signatures;
    private final SecureRandom random;

    /**
     * Creates a new {@code MessageEncryptor}.
     *
     * @param keys       keyring used to find recipient keys
     * @param signatures creates the signature of signed messages
     * @param random     randomness source for session keys
     */
    public MessageEncryptor(KeyLookup keys, SignatureCreator signatures, SecureRandom random) {
        this.keys = keys;
        this.signatures = signatures;
        this.random = random;
    }

    /**
     * Encrypts a stream.
     *
     * @param in         plaintext
     * @param out        receives the encrypted message (not closed)
     * @param recipients fingerprints of the recipients' keys
     * @param signer     optional; the signer's own key is added as a recipient so the sender can
     *                   still read the message later
     * @param armor      ASCII armored output instead of binary
     * @param textMode   data is UTF-8 text (compressed, marked as text)
     * @param fileName   file name stored in the message, may be empty
     * @throws IOException      on stream errors
     * @throws PgpUserException e.g. {@link PgpError#CANNOT_ENCRYPT_TO}
     */
    public void encrypt(InputStream in, OutputStream out, List<String> recipients, UnlockedSigningKey signer,
                        boolean armor, boolean textMode, String fileName) throws IOException, PgpUserException {
        Map<Long, PGPPublicKey> encKeys = encryptionKeys(recipients, signer);
        OutputStream target = armor ? Armor.armoredOutput(out) : Armor.nonClosing(out);
        try {
            PGPEncryptedDataGenerator encGen = new PGPEncryptedDataGenerator(
                    new BcPGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256)
                            .setWithIntegrityPacket(true)
                            .setSecureRandom(random));
            for (PGPPublicKey k : encKeys.values()) {
                encGen.addMethod(new BcPublicKeyKeyEncryptionMethodGenerator(k).setSecureRandom(random));
            }
            OutputStream encOut = encGen.open(target, new byte[Armor.BUFFER]);
            PGPCompressedDataGenerator compGen = null;
            OutputStream payload = encOut;
            if (textMode) {
                compGen = new PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB);
                payload = compGen.open(encOut);
            }
            writeLiteral(in, payload, signer, textMode, fileName);
            if (compGen != null) compGen.close();
            encGen.close();
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.ENCRYPTION_FAILED, e);
        } finally {
            target.close();
        }
    }

    /**
     * Encrypts text to an ASCII armored message.
     *
     * @param text       plaintext
     * @param recipients recipient fingerprints
     * @param signer     optional signing key
     * @return armored message
     * @throws IOException      never in practice
     * @throws PgpUserException see {@link #encrypt}
     */
    public String encryptText(String text, List<String> recipients, UnlockedSigningKey signer)
            throws IOException, PgpUserException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        encrypt(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), out, recipients,
                signer, true, true, "");
        return out.toString(StandardCharsets.US_ASCII.name());
    }

    /**
     * Resolves the encryption subkeys of all recipients (plus the signer's own key).
     *
     * @param recipients recipient fingerprints
     * @param signer     optional signer
     * @return encryption keys by key ID (deduplicated)
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException if a recipient has no usable encryption key or none is given
     */
    private Map<Long, PGPPublicKey> encryptionKeys(List<String> recipients, UnlockedSigningKey signer)
            throws IOException, PgpUserException {
        Map<Long, PGPPublicKey> result = new LinkedHashMap<>();
        for (String fp : recipients) {
            PGPPublicKeyRing ring = keys.publicRing(fp);
            PGPPublicKey k = KeyAnalyzer.encryptionKey(ring);
            if (k == null) {
                throw new PgpUserException(PgpError.CANNOT_ENCRYPT_TO,
                        KeyAnalyzer.describe(ring, null, new Date()).label());
            }
            result.put(k.getKeyID(), k);
        }
        if (signer != null) {
            PGPPublicKey self = KeyAnalyzer.encryptionKey(keys.publicRing(signer.fingerprint()));
            if (self != null) result.put(self.getKeyID(), self);
        }
        if (result.isEmpty()) throw new PgpUserException(PgpError.NO_RECIPIENT);
        return result;
    }

    /**
     * Writes the (optionally signed) literal data packet.
     *
     * @param in       plaintext
     * @param out      encrypted (and maybe compressed) stream
     * @param signer   optional signing key
     * @param textMode mark data as UTF-8 text
     * @param fileName stored file name
     * @throws IOException  on stream errors
     * @throws PGPException on signing errors
     */
    private void writeLiteral(InputStream in, OutputStream out, UnlockedSigningKey signer, boolean textMode,
                              String fileName) throws IOException, PGPException {
        PGPSignatureGenerator sigGen = null;
        if (signer != null) {
            sigGen = signatures.generator(signer, PGPSignature.BINARY_DOCUMENT);
            sigGen.generateOnePassVersion(false).encode(out);
        }
        PGPLiteralDataGenerator litGen = new PGPLiteralDataGenerator();
        OutputStream lit = litGen.open(out, textMode ? PGPLiteralData.UTF8 : PGPLiteralData.BINARY,
                fileName == null ? "" : fileName, new Date(), new byte[Armor.BUFFER]);
        byte[] buf = new byte[Armor.BUFFER];
        int n;
        while ((n = in.read(buf)) != -1) {
            lit.write(buf, 0, n);
            if (sigGen != null) sigGen.update(buf, 0, n);
        }
        litGen.close();
        if (sigGen != null) sigGen.generate().encode(out);
    }
}
