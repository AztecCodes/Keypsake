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
import com.aztec.pgpforandroid.domain.model.DecryptionResult;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.domain.model.TextResult;

import org.bouncycastle.openpgp.PGPCompressedData;
import org.bouncycastle.openpgp.PGPEncryptedData;
import org.bouncycastle.openpgp.PGPEncryptedDataList;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPLiteralData;
import org.bouncycastle.openpgp.PGPMarker;
import org.bouncycastle.openpgp.PGPOnePassSignatureList;
import org.bouncycastle.openpgp.PGPPrivateKey;
import org.bouncycastle.openpgp.PGPPublicKeyEncryptedData;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignatureList;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyDataDecryptorFactory;
import org.bouncycastle.util.io.Streams;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Decrypts messages with the private keys in the keyring and verifies their signatures.
 * Messages without integrity protection are refused.
 */
public final class MessageDecryptor {

    private final KeyLookup keys;
    private final MessageReader reader;

    /**
     * @param keys   keyring with the private keys
     * @param reader reads the decrypted inner message
     */
    MessageDecryptor(KeyLookup keys, MessageReader reader) {
        this.keys = keys;
        this.reader = reader;
    }

    /** The encrypted session key packet we can decrypt, plus the matching key. */
    private static final class Match {
        /** Encrypted data addressed to one of our keys. */
        PGPPublicKeyEncryptedData data;
        /** The secret (sub)key able to decrypt it. */
        PGPSecretKey secretKey;
        /** The key ring the secret key belongs to. */
        PGPSecretKeyRing ring;
    }

    /**
     * Finds the key pair that can decrypt a message, so the UI can ask for the right passphrase.
     *
     * @param in the encrypted message (armored or binary)
     * @return fingerprint of the primary key to unlock
     * @throws IOException      on stream errors
     * @throws PgpUserException if the data is not an encrypted message or no key matches
     */
    public String findDecryptionKey(InputStream in) throws IOException, PgpUserException {
        return KeyRings.fingerprintOf(match(readEncryptedDataList(in)).ring.getPublicKey());
    }

    /**
     * Decrypts a message and verifies its signature, if it has one.
     *
     * @param in         encrypted message (armored or binary)
     * @param out        receives the plaintext; on failure it may contain partial data
     * @param passphrase passphrase of the matching private key
     * @return file name and signature status
     * @throws IOException      on stream errors
     * @throws PgpUserException e.g. {@link PgpError#WRONG_PASSPHRASE}, {@link PgpError#INTEGRITY_CHECK_FAILED}
     */
    public DecryptionResult decrypt(InputStream in, OutputStream out, char[] passphrase)
            throws IOException, PgpUserException {
        Match m = match(readEncryptedDataList(in));
        PGPPrivateKey privateKey = KeyRings.unlock(m.secretKey, passphrase);
        try {
            InputStream clear = m.data.getDataStream(new BcPublicKeyDataDecryptorFactory(privateKey));
            if (!m.data.isIntegrityProtected() && !m.data.isAEAD()) {
                throw new PgpUserException(PgpError.NO_INTEGRITY_PROTECTION);
            }
            DecryptionResult result = reader.read(new BcPGPObjectFactory(clear), out);
            Streams.drain(clear);
            if (!m.data.isAEAD() && !m.data.verify()) {
                throw new PgpUserException(PgpError.INTEGRITY_CHECK_FAILED);
            }
            return result;
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.DECRYPTION_FAILED, e);
        }
    }

    /**
     * Decrypts a pasted text message.
     *
     * @param armored    armored message, text before the header is ignored
     * @param passphrase passphrase of the matching private key
     * @return plaintext and signature status
     * @throws IOException      never in practice
     * @throws PgpUserException see {@link #decrypt}
     */
    public TextResult decryptText(String armored, char[] passphrase) throws IOException, PgpUserException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DecryptionResult r = decrypt(Armor.textStream(armored, Armor.BEGIN_MESSAGE), out, passphrase);
        return new TextResult(r.signature, out.toString(StandardCharsets.UTF_8.name()));
    }

    /**
     * Finds the first encrypted session key packet for which we have a usable private key.
     *
     * @param list encrypted data packets of the message
     * @return the match
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException {@link PgpError#NO_MATCHING_KEY} or {@link PgpError#PASSWORD_ENCRYPTED}
     */
    private Match match(PGPEncryptedDataList list) throws IOException, PgpUserException {
        List<String> ids = new ArrayList<>();
        boolean passwordOnly = true;
        for (PGPEncryptedData ed : list) {
            if (!(ed instanceof PGPPublicKeyEncryptedData)) continue;
            passwordOnly = false;
            PGPPublicKeyEncryptedData pk = (PGPPublicKeyEncryptedData) ed;
            long id = pk.getKeyID();
            ids.add(String.format(Locale.ROOT, "%016X", id));
            PGPSecretKeyRing ring = keys.secretRingForKeyId(id);
            if (ring == null) continue;
            PGPSecretKey sk = ring.getSecretKey(id);
            if (sk == null || sk.isPrivateKeyEmpty()) continue;
            Match m = new Match();
            m.data = pk;
            m.secretKey = sk;
            m.ring = ring;
            return m;
        }
        if (passwordOnly) throw new PgpUserException(PgpError.PASSWORD_ENCRYPTED);
        throw new PgpUserException(PgpError.NO_MATCHING_KEY, String.join(", ", ids));
    }

    /**
     * Reads the encrypted data packets at the start of a message.
     *
     * @param raw message (armored or binary)
     * @return the encrypted data list
     * @throws PgpUserException {@link PgpError#NOT_PGP_MESSAGE} or {@link PgpError#NOT_ENCRYPTED}
     */
    private PGPEncryptedDataList readEncryptedDataList(InputStream raw) throws PgpUserException {
        Object o;
        try {
            BcPGPObjectFactory factory = new BcPGPObjectFactory(PGPUtil.getDecoderStream(raw));
            o = factory.nextObject();
            while (o instanceof PGPMarker) o = factory.nextObject();
        } catch (IOException | RuntimeException e) {
            throw new PgpUserException(PgpError.NOT_PGP_MESSAGE, e);
        }
        if (o instanceof PGPEncryptedDataList) return (PGPEncryptedDataList) o;
        if (o instanceof PGPCompressedData || o instanceof PGPOnePassSignatureList
                || o instanceof PGPLiteralData || o instanceof PGPSignatureList) {
            throw new PgpUserException(PgpError.NOT_ENCRYPTED);
        }
        throw new PgpUserException(PgpError.NOT_PGP_MESSAGE);
    }
}
