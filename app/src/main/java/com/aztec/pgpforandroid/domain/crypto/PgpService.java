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
import com.aztec.pgpforandroid.domain.model.SignatureResult;
import com.aztec.pgpforandroid.domain.model.TextResult;

import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.SecureRandom;
import java.util.List;

/**
 * Facade over the OpenPGP operations used by the UI: encryption, decryption, signing and
 * verification. Hides the individual services ({@link MessageEncryptor}, {@link MessageDecryptor},
 * {@link SignatureCreator}, {@link SignatureVerifier}) behind one entry point.
 *
 * <p>All methods block and must be called from a background thread.
 */
public final class PgpService {

    private final KeyLookup keys;
    private final MessageEncryptor encryptor;
    private final MessageDecryptor decryptor;
    private final SignatureCreator signer;
    private final SignatureVerifier verifier;

    /**
     * Creates the service and its collaborators.
     *
     * @param keys keyring
     */
    public PgpService(KeyLookup keys) {
        SecureRandom random = new SecureRandom();
        MessageReader reader = new MessageReader(keys);
        this.keys = keys;
        this.signer = new SignatureCreator(random);
        this.encryptor = new MessageEncryptor(keys, signer, random);
        this.decryptor = new MessageDecryptor(keys, reader);
        this.verifier = new SignatureVerifier(keys, reader);
    }

    /**
     * Unlocks the signing (sub)key of a key pair.
     *
     * @param fingerprint fingerprint of the key pair
     * @param passphrase  its passphrase
     * @return the unlocked key
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException e.g. {@link PgpError#WRONG_PASSPHRASE}, {@link PgpError#CANNOT_SIGN_WITH_KEY}
     */
    public UnlockedSigningKey unlockSigner(String fingerprint, char[] passphrase)
            throws IOException, PgpUserException {
        PGPPublicKeyRing pub = keys.publicRing(fingerprint);
        PGPSecretKeyRing sec = keys.secretRing(fingerprint);
        PGPSecretKey sk = KeyAnalyzer.signingKey(pub, sec);
        if (sk == null) throw new PgpUserException(PgpError.CANNOT_SIGN_WITH_KEY);
        PGPPublicKey pk = pub.getPublicKey(sk.getKeyID());
        return new UnlockedSigningKey(KeyRings.unlock(sk, passphrase), pk != null ? pk : sk.getPublicKey(),
                KeyRings.fingerprintOf(pub.getPublicKey()));
    }

    /**
     * Encrypts a stream.
     *
     * @see MessageEncryptor#encrypt
     * @param in         plaintext
     * @param out        receives the encrypted message
     * @param recipients recipient fingerprints
     * @param signer     optional signing key
     * @param armor      ASCII armored output
     * @param textMode   data is text
     * @param fileName   stored file name
     * @throws IOException      on stream errors
     * @throws PgpUserException on expected failures
     */
    public void encrypt(InputStream in, OutputStream out, List<String> recipients, UnlockedSigningKey signer,
                        boolean armor, boolean textMode, String fileName) throws IOException, PgpUserException {
        encryptor.encrypt(in, out, recipients, signer, armor, textMode, fileName);
    }

    /**
     * Encrypts text to an armored message.
     *
     * @see MessageEncryptor#encryptText
     * @param text       plaintext
     * @param recipients recipient fingerprints
     * @param signer     optional signing key
     * @return armored message
     * @throws IOException      never in practice
     * @throws PgpUserException on expected failures
     */
    public String encryptText(String text, List<String> recipients, UnlockedSigningKey signer)
            throws IOException, PgpUserException {
        return encryptor.encryptText(text, recipients, signer);
    }

    /**
     * Finds the key needed to decrypt a message stream.
     *
     * @see MessageDecryptor#findDecryptionKey
     * @param in encrypted message
     * @return fingerprint of the key to unlock
     * @throws IOException      on stream errors
     * @throws PgpUserException if no key matches
     */
    public String findDecryptionKey(InputStream in) throws IOException, PgpUserException {
        return decryptor.findDecryptionKey(in);
    }

    /**
     * Same as {@link #findDecryptionKey(InputStream)} for pasted text.
     *
     * @param armored armored message
     * @return fingerprint of the key to unlock
     * @throws IOException      never in practice
     * @throws PgpUserException if no key matches
     */
    public String findDecryptionKey(String armored) throws IOException, PgpUserException {
        return decryptor.findDecryptionKey(Armor.textStream(armored, Armor.BEGIN_MESSAGE));
    }

    /**
     * Decrypts a message stream.
     *
     * @see MessageDecryptor#decrypt
     * @param in         encrypted message
     * @param out        receives the plaintext
     * @param passphrase passphrase of the matching key
     * @return file name and signature status
     * @throws IOException      on stream errors
     * @throws PgpUserException on expected failures
     */
    public DecryptionResult decrypt(InputStream in, OutputStream out, char[] passphrase)
            throws IOException, PgpUserException {
        return decryptor.decrypt(in, out, passphrase);
    }

    /**
     * Decrypts a pasted text message.
     *
     * @see MessageDecryptor#decryptText
     * @param armored    armored message
     * @param passphrase passphrase of the matching key
     * @return plaintext and signature status
     * @throws IOException      never in practice
     * @throws PgpUserException on expected failures
     */
    public TextResult decryptText(String armored, char[] passphrase) throws IOException, PgpUserException {
        return decryptor.decryptText(armored, passphrase);
    }

    /**
     * Creates a cleartext signature.
     *
     * @see SignatureCreator#clearSign
     * @param text text to sign
     * @param key  unlocked signing key
     * @return cleartext signed message
     * @throws IOException      never in practice
     * @throws PgpUserException on expected failures
     */
    public String clearSign(String text, UnlockedSigningKey key) throws IOException, PgpUserException {
        return signer.clearSign(text, key);
    }

    /**
     * Creates a detached signature.
     *
     * @see SignatureCreator#signDetached
     * @param data   data to sign
     * @param sigOut receives the signature
     * @param key    unlocked signing key
     * @param armor  armored output
     * @throws IOException      on stream errors
     * @throws PgpUserException on expected failures
     */
    public void signDetached(InputStream data, OutputStream sigOut, UnlockedSigningKey key, boolean armor)
            throws IOException, PgpUserException {
        signer.signDetached(data, sigOut, key, armor);
    }

    /**
     * Verifies signed text.
     *
     * @see SignatureVerifier#verifyText
     * @param text signed text
     * @return text and signature status
     * @throws IOException      never in practice
     * @throws PgpUserException on expected failures
     */
    public TextResult verifyText(String text) throws IOException, PgpUserException {
        return verifier.verifyText(text);
    }

    /**
     * Verifies a detached signature.
     *
     * @see SignatureVerifier#verifyDetached
     * @param data      signed data
     * @param signature detached signature
     * @return signature status
     * @throws IOException      on stream errors
     * @throws PgpUserException on expected failures
     */
    public SignatureResult verifyDetached(InputStream data, InputStream signature)
            throws IOException, PgpUserException {
        return verifier.verifyDetached(data, signature);
    }
}
