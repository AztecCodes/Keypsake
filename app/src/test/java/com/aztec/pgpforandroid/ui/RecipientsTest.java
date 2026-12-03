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

import android.content.Context;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.MainActivity;
import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppContainer;
import com.aztec.pgpforandroid.domain.crypto.KeyGenerator;
import com.aztec.pgpforandroid.domain.crypto.PgpService;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Encrypting text for several recipients through the recipient chips. */
@RunWith(AndroidJUnit4.class)
public class RecipientsTest {

    private static final char[] PASS = "recipients pass".toCharArray();

    @Test
    public void addAndRemoveRecipientsAndEncryptForAll() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        AppContainer c = PgpApp.container(context);
        c.keys.addKeyPair(new KeyGenerator().generate("Alice <alice@example.org>", PASS, KeyType.ED25519, 0));
        KeyRepository bobsPhone = new KeyRepository(Files.createTempDirectory("bob").toFile());
        String bob = bobsPhone.addKeyPair(new KeyGenerator().generate("Bob <bob@example.org>", PASS, KeyType.ED25519, 0));
        c.keys.importKeys(new ByteArrayInputStream(bobsPhone.exportPublicArmored(bob).getBytes(StandardCharsets.UTF_8)));

        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                ((BottomNavigationView) a.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_text);
                idle();
                ChipGroup chips = a.findViewById(R.id.recipient_chips);
                TextInputLayout layout = a.findViewById(R.id.recipient_layout);
                MaterialAutoCompleteTextView dropdown = (MaterialAutoCompleteTextView) layout.getEditText();
                waitFor(() -> chips.getChildCount() == 1, "preselected recipient");

                // The dropdown offers only the key that isn't chosen yet; pick it.
                assertEquals(1, dropdown.getAdapter().getCount());
                dropdown.getOnItemClickListener().onItemClick(null, null, 0, 0);
                assertEquals(2, chips.getChildCount());
                assertTrue(!layout.isEnabled());

                // Removing every recipient blocks encryption with an error.
                ((Chip) chips.getChildAt(1)).performCloseIconClick();
                ((Chip) chips.getChildAt(0)).performCloseIconClick();
                assertEquals(0, chips.getChildCount());
                ((EditText) a.findViewById(R.id.input)).setText("for both of you");
                a.findViewById(R.id.encrypt).performClick();
                assertEquals(a.getString(R.string.choose_recipient), layout.getError().toString());

                dropdown.getOnItemClickListener().onItemClick(null, null, 0, 0);
                dropdown.getOnItemClickListener().onItemClick(null, null, 0, 0);
                assertEquals(2, chips.getChildCount());
                a.findViewById(R.id.encrypt).performClick();
                TextView output = a.findViewById(R.id.output_text);
                waitFor(() -> output.getText().toString().startsWith("-----BEGIN PGP MESSAGE-----"), "encrypted");
            });
            String[] msg = new String[1];
            s.onActivity(a -> msg[0] = ((TextView) a.findViewById(R.id.output_text)).getText().toString());
            assertEquals("for both of you", c.pgp.decryptText(msg[0], PASS.clone()).text);
            assertEquals("for both of you", new PgpService(bobsPhone).decryptText(msg[0], PASS.clone()).text);
        }
    }
}
