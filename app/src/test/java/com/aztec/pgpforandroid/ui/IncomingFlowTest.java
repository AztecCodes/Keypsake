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
package com.aztec.pgpforandroid.ui;

import static com.aztec.pgpforandroid.ui.TestUtil.idle;
import static com.aztec.pgpforandroid.ui.TestUtil.waitFor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.MainActivity;
import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppContainer;
import com.aztec.pgpforandroid.domain.crypto.KeyGenerator;
import com.aztec.pgpforandroid.domain.model.KeyType;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.Collections;

/** Content from other apps: share, "Open with" and the text selection menu. */
@RunWith(AndroidJUnit4.class)
public class IncomingFlowTest {

    private static final char[] PASS = "incoming pass".toCharArray();
    private Context context;
    private AppContainer c;
    private String fp;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        c = PgpApp.container(context);
        fp = c.keys.addKeyPair(new KeyGenerator().generate("Ina <ina@example.org>", PASS, KeyType.ED25519, 0));
    }

    private Intent intent(String action) {
        return new Intent(context, MainActivity.class).setAction(action);
    }

    private static int destination(MainActivity a) {
        NavHostFragment host = (NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host);
        return host.getNavController().getCurrentDestination().getId();
    }

    private static Fragment current(MainActivity a) {
        NavHostFragment host = (NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host);
        return host.getChildFragmentManager().getPrimaryNavigationFragment();
    }

    @Test
    public void sharedEncryptedTextOpensDecryption() throws Exception {
        String msg = c.pgp.encryptText("shared secret", Collections.singletonList(fp), null);
        Intent send = intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg);
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(send)) {
            s.onActivity(a -> {
                waitFor(() -> destination(a) == R.id.nav_text, "text screen");
                Fragment text = current(a);
                waitFor(() -> text.getChildFragmentManager().findFragmentByTag("text_decrypt") != null, "passphrase dialog");
                idle();
                assertEquals(msg, ((EditText) a.findViewById(R.id.input)).getText().toString());
                Dialog dialog = ((DialogFragment) text.getChildFragmentManager().findFragmentByTag("text_decrypt")).getDialog();
                ((EditText) dialog.findViewById(R.id.passphrase)).setText(new String(PASS));
                ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
                TextView output = a.findViewById(R.id.output_text);
                waitFor(() -> output.getText().toString().equals("shared secret"), "decrypted");
            });
        }
    }

    @Test
    public void sharedPublicKeyIsImportedAndShown() throws Exception {
        KeyRepository other = new KeyRepository(Files.createTempDirectory("other").toFile());
        String otherFp = other.addKeyPair(new KeyGenerator().generate("Otto <otto@example.org>", PASS, KeyType.ED25519, 0));
        String shared = "Hi, here is my key:\n" + other.exportPublicArmored(otherFp);
        Intent send = intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shared);
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(send)) {
            s.onActivity(a -> {
                // After a single-key import the key's details are opened.
                waitFor(() -> destination(a) == R.id.key_details, "key details");
                waitFor(() -> ((TextView) a.findViewById(R.id.fingerprint)).getText().toString()
                        .replace(" ", "").equals(otherFp), "imported key");
            });
        }
        assertEquals("Otto", c.keys.info(otherFp).name);
    }

    @Test
    public void selectedTextIsEncryptedAndReturnedToTheCallingApp() {
        Intent process = intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
                .putExtra(Intent.EXTRA_PROCESS_TEXT, "meet at noon");
        try (ActivityScenario<MainActivity> s = ActivityScenario.launchActivityForResult(process)) {
            s.onActivity(a -> {
                waitFor(() -> destination(a) == R.id.nav_text, "text screen");
                waitFor(() -> "meet at noon".equals(((EditText) a.findViewById(R.id.input)).getText().toString()), "input");
                a.findViewById(R.id.encrypt).performClick();
                waitFor(() -> ((TextView) a.findViewById(R.id.output_text)).getText().toString()
                        .startsWith("-----BEGIN PGP MESSAGE-----"), "encrypted");
                a.findViewById(R.id.replace).performClick();
            });
            assertEquals(Activity.RESULT_OK, s.getResult().getResultCode());
            String returned = s.getResult().getResultData().getStringExtra(Intent.EXTRA_PROCESS_TEXT);
            assertTrue(returned, returned.startsWith("-----BEGIN PGP MESSAGE-----"));
        }
    }

    @Test
    public void openedEncryptedFileOpensFileDecryption() throws Exception {
        File dir = Files.createTempDirectory("in").toFile();
        File enc = new File(dir, "notes.txt.gpg");
        try (FileOutputStream out = new FileOutputStream(enc)) {
            c.pgp.encrypt(new java.io.ByteArrayInputStream("file body".getBytes()), out,
                    Collections.singletonList(fp), null, false, false, "notes.txt");
        }
        Intent view = intent(Intent.ACTION_VIEW).setDataAndType(Uri.fromFile(enc), "application/pgp-encrypted");
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(view)) {
            s.onActivity(a -> {
                waitFor(() -> destination(a) == R.id.nav_files, "files screen");
                waitFor(() -> "notes.txt.gpg".equals(((TextView) a.findViewById(R.id.file_name)).getText().toString()), "file");
                Fragment files = current(a);
                waitFor(() -> files.getChildFragmentManager().findFragmentByTag("file_decrypt") != null, "passphrase dialog");
            });
        }
    }
}
