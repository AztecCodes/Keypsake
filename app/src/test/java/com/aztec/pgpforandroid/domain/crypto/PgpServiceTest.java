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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.domain.model.DecryptionResult;
import com.aztec.pgpforandroid.domain.model.ImportResult;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.domain.model.SignatureResult;
import com.aztec.pgpforandroid.domain.model.TextResult;

import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class PgpServiceTest {

    static final char[] PASS = "correct horse".toCharArray();

    /** Key generation is slow-ish (RSA), so generate once and reuse. */
    static PGPSecretKeyRing aliceEd;
    static PGPSecretKeyRing bobRsa;

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @BeforeClass
    public static void generateKeys() throws Exception {
        aliceEd = new KeyGenerator().generate("Alice Example <alice@example.org>", PASS, KeyType.ED25519, 0);
        bobRsa = new KeyGenerator().generate("Bob <bob@example.org>", PASS, KeyType.RSA_2048, 365L * 86400);
    }

    private KeyRepository newRepo() throws Exception {
        return new KeyRepository(tmp.newFolder());
    }

    private KeyRepository repoWithKeys(KeyRepository repo) throws Exception {
        repo.addKeyPair(aliceEd);
        repo.addKeyPair(bobRsa);
        return repo;
    }

    private static String fp(PGPSecretKeyRing ring) {
        return KeyRings.fingerprintOf(ring.getPublicKey());
    }

    @Test
    public void generatedKeysDescribeCorrectly() throws Exception {
        KeyRepository repo = repoWithKeys(newRepo());
        KeyInfo alice = repo.info(fp(aliceEd));
        assertEquals("Ed25519 / Cv25519", alice.algorithm);
        assertEquals("Alice Example", alice.name);
        assertEquals("alice@example.org", alice.email);
        assertTrue(alice.hasSecret);
        assertTrue(alice.canEncrypt);
        assertTrue(alice.canSign);
        assertEquals(null, alice.expires);

        KeyInfo bob = repo.info(fp(bobRsa));
        assertEquals("RSA 2048", bob.algorithm);
        assertTrue(bob.expires != null);
        assertFalse(bob.expired);
        assertTrue(bob.canEncrypt && bob.canSign);
    }

    @Test
    public void repositoryPersistsAcrossInstances() throws Exception {
        File dir = tmp.newFolder();
        repoWithKeys(new KeyRepository(dir));
        List<KeyInfo> keys = new KeyRepository(dir).listKeys();
        assertEquals(2, keys.size());
        assertTrue(keys.get(0).hasSecret);
    }

    @Test
    public void textRoundTripWithSignature() throws Exception {
        KeyRepository repo = repoWithKeys(newRepo());
        PgpService ops = new PgpService(repo);
        String msg = "Grüezi Bob!\nÄnderungen: €, 😀\n";

        UnlockedSigningKey signer = ops.unlockSigner(fp(aliceEd), PASS);
        String armored = ops.encryptText(msg, Collections.singletonList(fp(bobRsa)), signer);
        assertTrue(armored.startsWith("-----BEGIN PGP MESSAGE-----"));

        assertEquals(fp(bobRsa), ops.findDecryptionKey(armored));
        TextResult r = ops.decryptText("some leading text\n" + armored, PASS);
        assertEquals(msg, r.text);
        assertEquals(SignatureResult.Status.VALID, r.signature.status);
        assertEquals(fp(aliceEd), r.signature.signerFingerprint);
        assertFalse(r.signature.signerKeyNotValid);
    }

    @Test
    public void unsignedMessageReportsNotSigned() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        String armored = ops.encryptText("hi", Collections.singletonList(fp(aliceEd)), null);
        TextResult r = ops.decryptText(armored, PASS);
        assertEquals("hi", r.text);
        assertEquals(SignatureResult.Status.NOT_SIGNED, r.signature.status);
    }

    @Test
    public void wrongPassphraseIsRejected() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        String armored = ops.encryptText("secret", Collections.singletonList(fp(aliceEd)), null);
        try {
            ops.decryptText(armored, "nope".toCharArray());
            fail();
        } catch (PgpUserException expected) {
            assertEquals(PgpError.WRONG_PASSPHRASE, expected.getError());
        }
        try {
            ops.unlockSigner(fp(bobRsa), "nope".toCharArray());
            fail();
        } catch (PgpUserException expected) {
            assertEquals(PgpError.WRONG_PASSPHRASE, expected.getError());
        }
    }

    @Test
    public void senderCanDecryptOwnSignedMessage() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        UnlockedSigningKey signer = ops.unlockSigner(fp(aliceEd), PASS);
        String armored = ops.encryptText("note to self", Collections.singletonList(fp(bobRsa)), signer);

        // A repo that only has Alice's key pair (Bob's public key only).
        KeyRepository aliceOnly = newRepo();
        aliceOnly.addKeyPair(aliceEd);
        aliceOnly.importKeys(new ByteArrayInputStream(
                Armor.armor(KeyRings.publicRingOf(bobRsa).getEncoded()).getBytes(StandardCharsets.US_ASCII)));
        PgpService aliceOps = new PgpService(aliceOnly);
        assertEquals(fp(aliceEd), aliceOps.findDecryptionKey(armored));
        assertEquals("note to self", aliceOps.decryptText(armored, PASS).text);
    }

    @Test
    public void noMatchingKeyGivesUsefulError() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        String armored = ops.encryptText("x", Collections.singletonList(fp(bobRsa)), null);

        KeyRepository other = newRepo();
        other.addKeyPair(aliceEd);
        try {
            new PgpService(other).findDecryptionKey(armored);
            fail();
        } catch (PgpUserException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("None of your private keys"));
        }
    }

    @Test
    public void largeBinaryFileRoundTrip() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        byte[] data = new byte[3 * 1024 * 1024 + 17];
        new Random(42).nextBytes(data);

        for (boolean armor : new boolean[]{false, true}) {
            ByteArrayOutputStream enc = new ByteArrayOutputStream();
            UnlockedSigningKey signer = ops.unlockSigner(fp(bobRsa), PASS);
            ops.encrypt(new ByteArrayInputStream(data), enc, Collections.singletonList(fp(aliceEd)),
                    signer, armor, false, "photo.jpg");

            ByteArrayOutputStream dec = new ByteArrayOutputStream();
            DecryptionResult r = ops.decrypt(new ByteArrayInputStream(enc.toByteArray()), dec, PASS);
            assertArrayEquals(data, dec.toByteArray());
            assertEquals("photo.jpg", r.fileName);
            assertEquals(SignatureResult.Status.VALID, r.signature.status);
        }
    }

    @Test
    public void tamperedCiphertextIsRejected() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        byte[] data = new byte[10000];
        ByteArrayOutputStream enc = new ByteArrayOutputStream();
        ops.encrypt(new ByteArrayInputStream(data), enc, Collections.singletonList(fp(aliceEd)),
                null, false, false, "zeros.bin");
        byte[] bytes = enc.toByteArray();
        bytes[bytes.length - 100] ^= 0x01;
        try {
            ops.decrypt(new ByteArrayInputStream(bytes), new ByteArrayOutputStream(), PASS);
            fail("tampering not detected");
        } catch (PgpUserException expected) {
            // ok
        }
    }

    @Test
    public void clearSignAndVerify() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        String text = "-- dashed line\nHello   \nFrom here\n\n";
        String signed = ops.clearSign(text, ops.unlockSigner(fp(bobRsa), PASS));
        assertTrue(signed.startsWith("-----BEGIN PGP SIGNED MESSAGE-----"));
        assertTrue(signed.contains("\n- -- dashed line\n"));

        TextResult r = ops.verifyText(signed);
        assertEquals(SignatureResult.Status.VALID, r.signature.status);
        assertEquals("-- dashed line\nHello\nFrom here", r.text);

        String tampered = signed.replace("Hello", "Hallo");
        assertEquals(SignatureResult.Status.INVALID, ops.verifyText(tampered).signature.status);
    }

    @Test
    public void detachedSignatureAndVerify() throws Exception {
        PgpService ops = new PgpService(repoWithKeys(newRepo()));
        byte[] data = "file contents".getBytes(StandardCharsets.UTF_8);
        for (boolean armor : new boolean[]{true, false}) {
            ByteArrayOutputStream sig = new ByteArrayOutputStream();
            ops.signDetached(new ByteArrayInputStream(data), sig, ops.unlockSigner(fp(aliceEd), PASS), armor);
            SignatureResult ok = ops.verifyDetached(new ByteArrayInputStream(data),
                    new ByteArrayInputStream(sig.toByteArray()));
            assertEquals(SignatureResult.Status.VALID, ok.status);
            SignatureResult bad = ops.verifyDetached(new ByteArrayInputStream("other".getBytes()),
                    new ByteArrayInputStream(sig.toByteArray()));
            assertEquals(SignatureResult.Status.INVALID, bad.status);
        }
        // Signer unknown to the verifying repository
        ByteArrayOutputStream sig = new ByteArrayOutputStream();
        ops.signDetached(new ByteArrayInputStream(data), sig, ops.unlockSigner(fp(aliceEd), PASS), true);
        SignatureResult unknown = new PgpService(newRepo()).verifyDetached(
                new ByteArrayInputStream(data), new ByteArrayInputStream(sig.toByteArray()));
        assertEquals(SignatureResult.Status.UNKNOWN_KEY, unknown.status);
    }

    @Test
    public void exportImportRoundTrip() throws Exception {
        KeyRepository repo = repoWithKeys(newRepo());
        String pub = repo.exportPublicArmored(fp(aliceEd));
        String sec = repo.exportSecretArmored(fp(bobRsa));
        assertTrue(pub.startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----"));
        assertTrue(sec.startsWith("-----BEGIN PGP PRIVATE KEY BLOCK-----"));
        assertFalse(pub.contains("Version:"));

        KeyRepository other = newRepo();
        ImportResult r = other.importKeys(
                new ByteArrayInputStream(("junk before\n" + pub + "\n" + sec).getBytes(StandardCharsets.US_ASCII)));
        assertEquals(2, r.imported.size());
        assertEquals(1, r.secretKeys);
        assertFalse(other.info(fp(aliceEd)).hasSecret);
        assertTrue(other.info(fp(bobRsa)).hasSecret);

        // Re-import merges instead of duplicating
        ImportResult again = other.importKeys(new ByteArrayInputStream(pub.getBytes()));
        assertEquals(1, again.updated.size());
        assertEquals(2, other.listKeys().size());

        // Binary minimal export imports as well
        byte[] minimal = repo.exportPublicMinimal(fp(bobRsa));
        KeyRepository third = newRepo();
        third.importKeys(new ByteArrayInputStream(minimal));
        assertTrue(third.info(fp(bobRsa)).canEncrypt);

        other.delete(fp(bobRsa));
        assertEquals(1, other.listKeys().size());
    }

    @Test
    public void importRejectsGarbage() throws Exception {
        try {
            newRepo().importKeys(new ByteArrayInputStream("hello world".getBytes()));
            fail();
        } catch (Exception expected) {
            // PgpUserException or IOException
        }
    }

    @Test
    public void userIdParsing() {
        assertArrayEquals(new String[]{"Jane Doe", "jane@x.org"}, KeyInfo.splitUserId("Jane Doe <jane@x.org>"));
        assertArrayEquals(new String[]{"", "jane@x.org"}, KeyInfo.splitUserId("jane@x.org"));
        assertArrayEquals(new String[]{"Just A Name", ""}, KeyInfo.splitUserId("Just A Name"));
        assertArrayEquals(new String[]{"", "a@b.c"}, KeyInfo.splitUserId("<a@b.c>"));
        assertEquals("Jane <j@x.org>", KeyInfo.buildUserId(" Jane ", "j@x.org"));
        assertNotEquals("", KeyInfo.formatFingerprint("0123456789ABCDEF0123456789ABCDEF01234567"));
    }
}
