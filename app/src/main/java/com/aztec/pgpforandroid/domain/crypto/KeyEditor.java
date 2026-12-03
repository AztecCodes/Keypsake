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
import com.aztec.pgpforandroid.domain.model.RevocationReason;

import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.bcpg.SignatureSubpacketTags;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPPrivateKey;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureGenerator;
import org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator;
import org.bouncycastle.openpgp.operator.PBESecretKeyDecryptor;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;

/**
 * Changes existing key pairs: expiration date, passphrase and revocation. Every change creates
 * new self-signatures with the primary key, exactly like {@code gpg --quick-set-expire},
 * {@code gpg --passwd} and {@code gpg --gen-revoke}, so other OpenPGP software understands it.
 *
 * <p>Changes to expiration and revocation only reach others when the updated public key is
 * shared again.
 */
public final class KeyEditor {

    private final SecureRandom random;

    /** Creates an editor using a new {@link SecureRandom}. */
    public KeyEditor() {
        this(new SecureRandom());
    }

    /**
     * Creates an editor.
     *
     * @param random randomness source (salts, signature nonces)
     */
    public KeyEditor(SecureRandom random) {
        this.random = random;
    }

    /**
     * Checks a passphrase by unlocking the first private key that is on this device.
     *
     * @param ring       the key pair
     * @param passphrase passphrase to check (not wiped)
     * @throws PgpUserException {@link PgpError#WRONG_PASSPHRASE} if it is wrong,
     *                          {@link PgpError#STUB_KEY} if no private key is on this device
     */
    public void verifyPassphrase(PGPSecretKeyRing ring, char[] passphrase) throws PgpUserException {
        for (Iterator<PGPSecretKey> it = ring.getSecretKeys(); it.hasNext(); ) {
            PGPSecretKey key = it.next();
            if (!key.isPrivateKeyEmpty()) {
                KeyRings.unlock(key, passphrase);
                return;
            }
        }
        throw new PgpUserException(PgpError.STUB_KEY);
    }

    /**
     * Re-encrypts all private keys of a key pair with a new passphrase. Stub keys (whose private
     * part is not on this device) are kept as they are.
     *
     * @param ring          the key pair
     * @param oldPassphrase current passphrase
     * @param newPassphrase new passphrase
     * @return the re-protected key pair
     * @throws PgpUserException {@link PgpError#WRONG_PASSPHRASE} if the current passphrase is wrong
     */
    public PGPSecretKeyRing changePassphrase(PGPSecretKeyRing ring, char[] oldPassphrase, char[] newPassphrase)
            throws PgpUserException {
        List<PGPSecretKey> keys = new ArrayList<>();
        try {
            PBESecretKeyDecryptor decryptor = KeyProtection.decryptor(oldPassphrase);
            for (PGPSecretKey key : ring) {
                if (key.isPrivateKeyEmpty()) {
                    keys.add(key);
                } else {
                    KeyRings.unlock(key, oldPassphrase); // clear error for a wrong passphrase
                    keys.add(PGPSecretKey.copyWithNewPassword(key, decryptor,
                            KeyProtection.encryptor(newPassphrase, random)));
                }
            }
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.KEY_EDIT_FAILED, e);
        }
        return new PGPSecretKeyRing(keys);
    }

    /**
     * Sets a new expiration date for the primary key and all (non-revoked) subkeys by issuing new
     * self-signatures. Also works for keys that already expired.
     *
     * @param ring       the key pair
     * @param passphrase passphrase of the primary key
     * @param expires    new expiration date, {@code null} for "never expires"
     * @return the updated key pair
     * @throws PgpUserException {@link PgpError#WRONG_PASSPHRASE}, {@link PgpError#STUB_KEY} or
     *                          {@link PgpError#KEY_EDIT_FAILED}
     */
    public PGPSecretKeyRing setExpiration(PGPSecretKeyRing ring, char[] passphrase, Date expires)
            throws PgpUserException {
        PGPPrivateKey privateKey = KeyRings.unlock(ring.getSecretKey(), passphrase);
        PGPPublicKey primary = ring.getPublicKey();
        try {
            PGPPublicKey newPrimary = primary;
            for (Iterator<String> it = primary.getUserIDs(); it.hasNext(); ) {
                String uid = it.next();
                PGPSignature old = KeyAnalyzer.selfCertification(primary, uid);
                if (old == null) continue; // invalid or revoked user ID stays untouched
                PGPSignatureGenerator gen = generator(primary, privateKey, old.getSignatureType(),
                        updated(old, primary, expires));
                newPrimary = PGPPublicKey.addCertification(newPrimary, uid, gen.generateCertification(uid, primary));
            }

            List<PGPPublicKey> keys = new ArrayList<>();
            keys.add(newPrimary);
            for (PGPPublicKey sub : list(ring)) {
                if (sub.isMasterKey()) continue;
                PGPSignature old = KeyAnalyzer.subkeyBinding(primary, sub);
                if (old == null) {
                    keys.add(sub); // revoked or unbound subkey: leave as it is
                    continue;
                }
                PGPSignatureGenerator gen = generator(primary, privateKey, PGPSignature.SUBKEY_BINDING,
                        updated(old, sub, expires));
                if (old.getUnhashedSubPackets() != null) {
                    gen.setUnhashedSubpackets(old.getUnhashedSubPackets()); // keeps embedded back-signatures
                }
                keys.add(PGPPublicKey.addCertification(sub, gen.generateCertification(primary, sub)));
            }
            return PGPSecretKeyRing.replacePublicKeys(ring, new PGPPublicKeyRing(keys));
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.KEY_EDIT_FAILED, e);
        }
    }

    /**
     * Revokes the whole key. A revoked key can no longer be used for encryption or new
     * signatures by anyone who has the updated public key. This can't be undone.
     *
     * @param ring       the key pair
     * @param passphrase passphrase of the primary key
     * @param reason     why the key is revoked
     * @return the key pair including the revocation signature
     * @throws PgpUserException {@link PgpError#WRONG_PASSPHRASE}, {@link PgpError#STUB_KEY} or
     *                          {@link PgpError#KEY_EDIT_FAILED}
     */
    public PGPSecretKeyRing revoke(PGPSecretKeyRing ring, char[] passphrase, RevocationReason reason)
            throws PgpUserException {
        PGPPrivateKey privateKey = KeyRings.unlock(ring.getSecretKey(), passphrase);
        PGPPublicKey primary = ring.getPublicKey();
        try {
            PGPSignatureSubpacketGenerator attrs = new PGPSignatureSubpacketGenerator();
            attrs.setSignatureCreationTime(false, now());
            attrs.setIssuerFingerprint(false, primary);
            attrs.setRevocationReason(false, reason.code, "");
            PGPSignature revocation = generator(primary, privateKey, PGPSignature.KEY_REVOCATION, attrs)
                    .generateCertification(primary);

            List<PGPPublicKey> keys = list(ring);
            keys.set(0, PGPPublicKey.addCertification(primary, revocation));
            return PGPSecretKeyRing.replacePublicKeys(ring, new PGPPublicKeyRing(keys));
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.KEY_EDIT_FAILED, e);
        }
    }

    /**
     * Copies the attributes of an existing self-signature with a new creation time and
     * expiration, so preferences, key flags and the primary user ID flag are kept.
     *
     * @param old     the current self-signature
     * @param key     the key the expiration applies to (expiration is relative to its creation)
     * @param expires new expiration date, {@code null} for none
     * @return attributes for the replacement signature
     * @throws PgpUserException {@link PgpError#KEY_EDIT_FAILED} if the date is before key creation
     */
    private PGPSignatureSubpacketGenerator updated(PGPSignature old, PGPPublicKey key, Date expires)
            throws PgpUserException {
        PGPSignatureSubpacketGenerator attrs = new PGPSignatureSubpacketGenerator(old.getHashedSubPackets());
        attrs.removePacketsOfType(SignatureSubpacketTags.CREATION_TIME);
        attrs.removePacketsOfType(SignatureSubpacketTags.KEY_EXPIRE_TIME);
        attrs.removePacketsOfType(SignatureSubpacketTags.EXPIRE_TIME);
        // The new signature must be strictly newer than the old one to take precedence.
        Date created = now();
        if (!created.after(old.getCreationTime())) created = new Date(old.getCreationTime().getTime() + 1000);
        attrs.setSignatureCreationTime(false, created);
        if (expires != null) {
            long seconds = (expires.getTime() - key.getCreationTime().getTime()) / 1000L;
            if (seconds <= 0) throw new PgpUserException(PgpError.KEY_EDIT_FAILED);
            attrs.setKeyExpirationTime(false, seconds);
        }
        return attrs;
    }

    /**
     * @param primary    primary public key
     * @param privateKey unlocked primary private key
     * @param type       signature type
     * @param attrs      hashed subpackets
     * @return an initialized signature generator (SHA-512)
     * @throws PGPException if Bouncy Castle fails
     */
    private PGPSignatureGenerator generator(PGPPublicKey primary, PGPPrivateKey privateKey, int type,
                                            PGPSignatureSubpacketGenerator attrs) throws PGPException {
        PGPSignatureGenerator gen = new PGPSignatureGenerator(
                new BcPGPContentSignerBuilder(primary.getAlgorithm(), HashAlgorithmTags.SHA512).setSecureRandom(random),
                primary);
        gen.init(type, privateKey);
        gen.setHashedSubpackets(attrs.generate());
        return gen;
    }

    /**
     * @param ring a key ring
     * @return its public keys, primary first
     */
    private static List<PGPPublicKey> list(PGPSecretKeyRing ring) {
        List<PGPPublicKey> keys = new ArrayList<>();
        for (Iterator<PGPPublicKey> it = ring.getPublicKeys(); it.hasNext(); ) keys.add(it.next());
        return keys;
    }

    /**
     * @return the current time with second precision (OpenPGP timestamps)
     */
    private static Date now() {
        return new Date((System.currentTimeMillis() / 1000L) * 1000L);
    }
}
