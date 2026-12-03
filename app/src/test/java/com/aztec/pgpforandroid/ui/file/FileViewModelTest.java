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
package com.aztec.pgpforandroid.ui.file;

import static com.aztec.pgpforandroid.ui.TestUtil.waitFor;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.di.AppContainer;
import com.aztec.pgpforandroid.domain.crypto.KeyGenerator;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.aztec.pgpforandroid.domain.model.SignatureResult;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Random;

/** Encrypt a file, decrypt it again and save the result, like the Files screen does. */
@RunWith(AndroidJUnit4.class)
public class FileViewModelTest {

    private Context context;
    private AppContainer c;
    private File dir;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        c = PgpApp.container(context);
        dir = Files.createTempDirectory("files").toFile();
    }

    private FileViewModel newViewModel() {
        return new FileViewModel(c.pgp, c.keys, c.documents, c.executors);
    }

    private String addKey(String userId, char[] pass) throws Exception {
        return c.keys.addKeyPair(new KeyGenerator().generate(userId, pass, KeyType.ED25519, 0));
    }

    private String lastMessage(FileViewModel vm) {
        return vm.messages().getValue().consume().resolve(context);
    }

    @Test
    public void encryptSignDecryptSave() throws Exception {
        char[] pass = "file pass".toCharArray();
        String fp = addKey("Fiona <f@example.org>", pass);
        File plain = new File(dir, "report.pdf");
        byte[] data = new byte[700_000];
        new Random(9).nextBytes(data);
        Files.write(plain.toPath(), data);

        FileViewModel vm = newViewModel();
        vm.setFile(Uri.fromFile(plain));
        vm.recipients = Collections.singletonList(fp);
        vm.signer = fp;
        vm.armor = true;
        assertEquals("report.pdf.asc", vm.encryptedName());

        // Encrypt + sign: passphrase is checked before the output location is requested.
        vm.requestSignedEncrypt(pass.clone());
        waitFor(() -> vm.pickEncryptedOutput().getValue() != null, "output picker");
        File encrypted = new File(dir, vm.pickEncryptedOutput().getValue().consume());
        vm.encrypt(Uri.fromFile(encrypted));
        waitFor(() -> vm.resultText().getValue() != null, "encryption");
        assertEquals(R.string.file_encrypted, (int) vm.resultText().getValue());
        assertTrue(new String(Files.readAllBytes(encrypted.toPath()), StandardCharsets.US_ASCII)
                .startsWith("-----BEGIN PGP MESSAGE-----"));

        // Decrypt: find key -> passphrase -> temp file -> save
        vm.setFile(Uri.fromFile(encrypted));
        vm.prepareDecrypt();
        waitFor(() -> vm.passphraseNeeded().getValue() != null, "key lookup");
        KeyInfo key = vm.passphraseNeeded().getValue().consume();
        assertEquals(fp, key.fingerprint);

        vm.decrypt(pass.clone());
        waitFor(() -> vm.saveDecrypted().getValue() != null, "decryption");
        assertEquals("report.pdf", vm.saveDecrypted().getValue().consume()); // name stored in the message
        assertEquals(SignatureResult.Status.VALID, vm.signature().getValue().status);

        File out = new File(dir, "restored.pdf");
        vm.saveDecryptedTo(Uri.fromFile(out));
        waitFor(() -> vm.resultText().getValue() != null, "save");
        assertArrayEquals(data, Files.readAllBytes(out.toPath()));
        assertTrue("temp file must be deleted", c.documents.hasNoTempFiles());
    }

    @Test
    public void wrongPassphraseLeavesNoTempFile() throws Exception {
        String fp = addKey("Gus <g@example.org>", "file pass".toCharArray());
        File plain = new File(dir, "a.txt");
        Files.write(plain.toPath(), "abc".getBytes(StandardCharsets.UTF_8));
        File enc = new File(dir, "a.txt.pgp");

        FileViewModel vm = newViewModel();
        vm.setFile(Uri.fromFile(plain));
        vm.recipients = Collections.singletonList(fp);
        vm.encrypt(Uri.fromFile(enc));
        waitFor(() -> vm.resultText().getValue() != null, "encryption");
        lastMessage(vm); // consume "encrypted"

        vm.setFile(Uri.fromFile(enc));
        vm.decrypt("wrong".toCharArray());
        waitFor(() -> !vm.busy().getValue(), "decryption attempt");
        assertEquals(context.getString(R.string.error_wrong_passphrase), lastMessage(vm));
        assertNull(vm.saveDecrypted().getValue());
        assertTrue(c.documents.hasNoTempFiles());
    }

    @Test
    public void wrongSigningPassphraseIsRejectedBeforeChoosingOutput() throws Exception {
        String fp = addKey("Hal <h@example.org>", "right".toCharArray());
        File plain = new File(dir, "x.txt");
        Files.write(plain.toPath(), "x".getBytes(StandardCharsets.UTF_8));
        FileViewModel vm = newViewModel();
        vm.setFile(Uri.fromFile(plain));
        vm.recipients = Collections.singletonList(fp);
        vm.signer = fp;

        vm.requestSignedEncrypt("wrong".toCharArray());
        waitFor(() -> !vm.busy().getValue(), "check");
        assertEquals(context.getString(R.string.error_wrong_passphrase), lastMessage(vm));
        assertNull(vm.pickEncryptedOutput().getValue());

        vm.requestSignedEncrypt("right".toCharArray());
        waitFor(() -> vm.pickEncryptedOutput().getValue() != null, "output picker");
        assertEquals("x.txt.pgp", vm.pickEncryptedOutput().getValue().consume());
    }
}
