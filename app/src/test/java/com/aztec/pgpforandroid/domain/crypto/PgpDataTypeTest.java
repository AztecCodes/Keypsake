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

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.domain.model.KeyType;

import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

public class PgpDataTypeTest {

    @ClassRule
    public static TemporaryFolder tmp = new TemporaryFolder();

    private static final char[] PASS = "p".toCharArray();
    private static KeyRepository repo;
    private static PgpService pgp;
    private static String fp;

    @BeforeClass
    public static void setUp() throws Exception {
        repo = new KeyRepository(tmp.newFolder());
        PGPSecretKeyRing ring = new KeyGenerator().generate("T <t@x.org>", PASS, KeyType.ED25519, 0);
        fp = repo.addKeyPair(ring);
        pgp = new PgpService(repo);
    }

    private static PgpDataType detect(byte[] b) {
        return PgpDataType.detect(b, b.length);
    }

    @Test
    public void armored() throws Exception {
        assertEquals(PgpDataType.PUBLIC_KEY, PgpDataType.detect("Hi, here's my key:\n" + repo.exportPublicArmored(fp)));
        assertEquals(PgpDataType.SECRET_KEY, PgpDataType.detect(repo.exportSecretArmored(fp)));
        assertEquals(PgpDataType.ENCRYPTED_MESSAGE,
                PgpDataType.detect(pgp.encryptText("x", Collections.singletonList(fp), null)));
        assertEquals(PgpDataType.CLEARTEXT_SIGNED, PgpDataType.detect(pgp.clearSign("x", pgp.unlockSigner(fp, PASS))));
        ByteArrayOutputStream sig = new ByteArrayOutputStream();
        pgp.signDetached(new ByteArrayInputStream(new byte[]{1}), sig, pgp.unlockSigner(fp, PASS), true);
        assertEquals(PgpDataType.SIGNATURE, detect(sig.toByteArray()));
        assertEquals(PgpDataType.UNKNOWN, PgpDataType.detect("Just a normal message"));
    }

    @Test
    public void binary() throws Exception {
        assertEquals(PgpDataType.PUBLIC_KEY, detect(repo.exportPublicMinimal(fp)));
        assertEquals(PgpDataType.SECRET_KEY, detect(repo.secretRing(fp).getEncoded()));
        ByteArrayOutputStream enc = new ByteArrayOutputStream();
        pgp.encrypt(new ByteArrayInputStream(new byte[100]), enc, Collections.singletonList(fp), null, false, false, "f");
        assertEquals(PgpDataType.ENCRYPTED_MESSAGE, detect(enc.toByteArray()));
        ByteArrayOutputStream sig = new ByteArrayOutputStream();
        pgp.signDetached(new ByteArrayInputStream(new byte[]{1}), sig, pgp.unlockSigner(fp, PASS), false);
        assertEquals(PgpDataType.SIGNATURE, detect(sig.toByteArray()));
        assertEquals(PgpDataType.UNKNOWN, detect("%PDF-1.7".getBytes(StandardCharsets.US_ASCII)));
        assertEquals(PgpDataType.UNKNOWN, detect(new byte[0]));
    }
}
