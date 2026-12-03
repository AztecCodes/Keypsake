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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.domain.model.RevocationReason;

import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;

public class KeyEditorTest {

    private static final char[] PASS = "old passphrase".toCharArray();
    private static final long DAY_MS = 24L * 3600 * 1000;

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final KeyEditor editor = new KeyEditor();

    private KeyRepository repoWith(PGPSecretKeyRing ring) throws Exception {
        KeyRepository repo = new KeyRepository(tmp.newFolder());
        repo.addKeyPair(ring);
        return repo;
    }

    @Test
    public void verifyPassphrase() throws Exception {
        PGPSecretKeyRing ring = new KeyGenerator().generate("V <v@x.org>", PASS, KeyType.ED25519, 0);
        editor.verifyPassphrase(ring, PASS);
        try {
            editor.verifyPassphrase(ring, "wrong".toCharArray());
            fail();
        } catch (PgpUserException e) {
            assertEquals(PgpError.WRONG_PASSPHRASE, e.getError());
        }
    }

    @Test
    public void changePassphrase() throws Exception {
        PGPSecretKeyRing ring = new KeyGenerator().generate("A <a@x.org>", PASS, KeyType.ED25519, 0);
        try {
            editor.changePassphrase(ring, "wrong".toCharArray(), "new passphrase".toCharArray());
            fail();
        } catch (PgpUserException e) {
            assertEquals(PgpError.WRONG_PASSPHRASE, e.getError());
        }

        PGPSecretKeyRing changed = editor.changePassphrase(ring, PASS, "new passphrase".toCharArray());
        KeyRepository repo = repoWith(ring);
        String fp = repo.updateKeyPair(changed);
        PgpService pgp = new PgpService(repo);
        String msg = pgp.encryptText("hi", Collections.singletonList(fp), null);
        assertEquals("hi", pgp.decryptText(msg, "new passphrase".toCharArray()).text);
        try {
            pgp.decryptText(msg, PASS);
            fail("old passphrase must no longer work");
        } catch (PgpUserException e) {
            assertEquals(PgpError.WRONG_PASSPHRASE, e.getError());
        }
        assertNotNull(pgp.unlockSigner(fp, "new passphrase".toCharArray()));
    }

    @Test
    public void extendExpiredKey() throws Exception {
        PGPSecretKeyRing ring = new KeyGenerator().generate("B <b@x.org>", PASS, KeyType.ED25519, 1);
        Thread.sleep(2100); // let the key expire (1 second lifetime)
        KeyRepository repo = repoWith(ring);
        String fp = KeyRings.fingerprintOf(ring.getPublicKey());
        KeyInfo before = repo.info(fp);
        assertTrue(before.expired);
        assertFalse(before.canEncrypt);

        Date inOneYear = new Date(System.currentTimeMillis() + 365 * DAY_MS);
        repo.updateKeyPair(editor.setExpiration(repo.secretRing(fp), PASS, inOneYear));
        KeyInfo after = repo.info(fp);
        assertFalse(after.expired);
        assertTrue(after.canEncrypt);
        assertTrue(after.canSign);
        assertEquals(inOneYear.getTime() / 1000, after.expires.getTime() / 1000, 2);

        // Usable again, also after reloading from disk.
        PgpService pgp = new PgpService(new KeyRepository(tmp.getRoot().listFiles()[0]));
        String msg = pgp.encryptText("back", Collections.singletonList(fp), pgp.unlockSigner(fp, PASS));
        assertTrue(pgp.decryptText(msg, PASS).signature.isValid());

        repo.updateKeyPair(editor.setExpiration(repo.secretRing(fp), PASS, null));
        assertNull(repo.info(fp).expires);
    }

    @Test
    public void expirationWorksForRsaAndKeepsUserIdsAndFlags() throws Exception {
        PGPSecretKeyRing ring = new KeyGenerator().generate("C <c@x.org>", PASS, KeyType.RSA_2048, 365L * 86400);
        KeyRepository repo = repoWith(ring);
        String fp = KeyRings.fingerprintOf(ring.getPublicKey());
        repo.updateKeyPair(editor.setExpiration(repo.secretRing(fp), PASS, new Date(System.currentTimeMillis() + 3 * 365 * DAY_MS)));
        KeyInfo k = repo.info(fp);
        assertEquals("C <c@x.org>", k.userId);
        assertEquals("RSA 2048", k.algorithm);
        assertTrue(k.canEncrypt && k.canSign && k.hasSecret);
    }

    @Test
    public void revoke() throws Exception {
        PGPSecretKeyRing ring = new KeyGenerator().generate("D <d@x.org>", PASS, KeyType.ED25519, 0);
        KeyRepository repo = repoWith(ring);
        String fp = KeyRings.fingerprintOf(ring.getPublicKey());
        try {
            editor.revoke(ring, "wrong".toCharArray(), RevocationReason.RETIRED);
            fail();
        } catch (PgpUserException e) {
            assertEquals(PgpError.WRONG_PASSPHRASE, e.getError());
        }
        repo.updateKeyPair(editor.revoke(repo.secretRing(fp), PASS, RevocationReason.COMPROMISED));
        KeyInfo k = repo.info(fp);
        assertTrue(k.revoked);
        assertFalse(k.canEncrypt);
        try {
            new PgpService(repo).encryptText("x", Collections.singletonList(fp), null);
            fail("must not encrypt to a revoked key");
        } catch (PgpUserException e) {
            assertEquals(PgpError.CANNOT_ENCRYPT_TO, e.getError());
        }

        // Others learn about the revocation by importing the updated public key.
        KeyRepository other = new KeyRepository(tmp.newFolder());
        other.importKeys(new ByteArrayInputStream(KeyRings.publicRingOf(ring).getEncoded()));
        assertFalse(other.info(fp).revoked);
        other.importKeys(new ByteArrayInputStream(repo.exportPublicArmored(fp).getBytes(StandardCharsets.US_ASCII)));
        assertTrue(other.info(fp).revoked);
    }
}
