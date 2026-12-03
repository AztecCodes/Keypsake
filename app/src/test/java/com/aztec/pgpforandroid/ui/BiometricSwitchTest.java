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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.hardware.biometrics.BiometricManager;
import android.os.Bundle;
import android.view.View;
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
import com.aztec.pgpforandroid.data.biometric.SoftKeySource;
import com.aztec.pgpforandroid.di.AppContainer;
import com.aztec.pgpforandroid.domain.crypto.KeyGenerator;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.aztec.pgpforandroid.ui.keys.KeysFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.After;
import org.junit.Test;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowBiometricManager;
import org.robolectric.shadows.ShadowBiometricPrompt;
import org.junit.runner.RunWith;

/**
 * The "Unlock with fingerprint" switch and unlocking with it. The system prompt is simulated by
 * Robolectric's BiometricPrompt shadow and the Keystore key by a software key; real sensors and
 * secure hardware need a device.
 */
@RunWith(AndroidJUnit4.class)
public class BiometricSwitchTest {

    private static final char[] PASS = "biometric pass".toCharArray();

    @After
    public void resetShadows() {
        ShadowBiometricPrompt.reset();
        ShadowBiometricManager.reset();
    }

    private static void setBiometrics(boolean available) {
        Context context = ApplicationProvider.getApplicationContext();
        BiometricManager bm = context.getSystemService(BiometricManager.class);
        ShadowBiometricManager shadow = Shadow.extract(bm);
        shadow.setCanAuthenticate(available);
        shadow.setAuthenticatorType(BiometricManager.Authenticators.BIOMETRIC_STRONG);
    }

    private static Fragment openDetails(MainActivity a, String fp) {
        NavHostFragment host = (NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host);
        Bundle args = new Bundle();
        args.putString(KeysFragment.ARG_FINGERPRINT, fp);
        host.getNavController().navigate(R.id.key_details, args);
        idle();
        return host.getChildFragmentManager().getPrimaryNavigationFragment();
    }

    private static void enterPassphrase(Fragment details, String passphrase) {
        waitFor(() -> details.getChildFragmentManager().findFragmentByTag("details_biometric") != null, "dialog");
        idle();
        Dialog dialog = ((DialogFragment) details.getChildFragmentManager().findFragmentByTag("details_biometric")).getDialog();
        ((EditText) dialog.findViewById(R.id.passphrase)).setText(passphrase);
        ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
    }

    private static String snackbar(MainActivity a) {
        TextView t = a.findViewById(com.google.android.material.R.id.snackbar_text);
        return t == null ? null : t.getText().toString();
    }

    @Test
    public void hiddenWithoutBiometrics() throws Exception {
        setBiometrics(false);
        AppContainer c = PgpApp.container(ApplicationProvider.getApplicationContext());
        String fp = c.keys.addKeyPair(new KeyGenerator().generate("Nina <nina@example.org>", PASS, KeyType.ED25519, 0));
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                openDetails(a, fp);
                waitFor(() -> a.findViewById(R.id.change_passphrase).getVisibility() == View.VISIBLE, "details");
                assertEquals(View.GONE, a.findViewById(R.id.biometric_row).getVisibility());
            });
        }
    }

    @Test
    public void turningOnChecksThePassphraseFirst() throws Exception {
        setBiometrics(true);
        Context context = ApplicationProvider.getApplicationContext();
        AppContainer c = PgpApp.container(context);
        c.vault.setKeySourceForTesting(new SoftKeySource()); // Robolectric has no Android Keystore
        String fp = c.keys.addKeyPair(new KeyGenerator().generate("Bea <bea@example.org>", PASS, KeyType.ED25519, 0));
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                Fragment details = openDetails(a, fp);
                View row = a.findViewById(R.id.biometric_row);
                waitFor(() -> row.getVisibility() == View.VISIBLE, "biometric switch");

                a.findViewById(R.id.biometric).performClick();
                enterPassphrase(details, "wrong");
                waitFor(() -> "Wrong passphrase".equals(snackbar(a)), "wrong passphrase");
                assertFalse(((android.widget.Checkable) a.findViewById(R.id.biometric)).isChecked());

                // Correct passphrase: the user is asked to confirm; cancelling stores nothing.
                a.findViewById(R.id.biometric).performClick();
                enterPassphrase(details, new String(PASS));
                waitFor(() -> ShadowBiometricPrompt.getCurrentPrompt() != null, "confirmation prompt");
                ShadowBiometricPrompt.authenticateCurrentSessionWithError(
                        android.hardware.biometrics.BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED, "Cancelled");
                idle();
                assertFalse(((android.widget.Checkable) a.findViewById(R.id.biometric)).isChecked());
                assertFalse(c.vault.has(fp));
            });
        }
    }

    @Test
    public void turnOnThenDecryptWithFingerprintOrPassphrase() throws Exception {
        setBiometrics(true);
        Context context = ApplicationProvider.getApplicationContext();
        AppContainer c = PgpApp.container(context);
        c.vault.setKeySourceForTesting(new SoftKeySource()); // Robolectric has no Android Keystore
        String fp = c.keys.addKeyPair(new KeyGenerator().generate("Finn <finn@example.org>", PASS, KeyType.ED25519, 0));
        String msg = c.pgp.encryptText("unlocked by finger", java.util.Collections.singletonList(fp), null);
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                Fragment details = openDetails(a, fp);
                waitFor(() -> a.findViewById(R.id.biometric_row).getVisibility() == View.VISIBLE, "switch");
                a.findViewById(R.id.biometric).performClick();
                enterPassphrase(details, new String(PASS));
                waitFor(() -> ShadowBiometricPrompt.getCurrentPrompt() != null, "confirmation prompt");
                ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully();
                waitFor(() -> c.vault.has(fp), "stored");
                assertTrue(((android.widget.Checkable) a.findViewById(R.id.biometric)).isChecked());
                ShadowBiometricPrompt.reset();

                // Decrypting now asks for the fingerprint instead of the passphrase.
                ((NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host))
                        .getNavController().popBackStack();
                ((BottomNavigationView) a.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_text);
                idle();
                ((EditText) a.findViewById(R.id.input)).setText(msg);
                a.findViewById(R.id.decrypt).performClick();
                waitFor(() -> ShadowBiometricPrompt.getCurrentPrompt() != null, "unlock prompt");
                ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully();
                TextView output = a.findViewById(R.id.output_text);
                waitFor(() -> output.getText().toString().equals("unlocked by finger"), "decrypted");
                ShadowBiometricPrompt.reset();

                // Errors such as too many attempts fall back to the passphrase dialog.
                Fragment text = ((NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host))
                        .getChildFragmentManager().getPrimaryNavigationFragment();
                a.findViewById(R.id.decrypt).performClick();
                waitFor(() -> ShadowBiometricPrompt.getCurrentPrompt() != null, "unlock prompt again");
                ShadowBiometricPrompt.authenticateCurrentSessionWithError(
                        android.hardware.biometrics.BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT, "Too many attempts");
                waitFor(() -> text.getChildFragmentManager().findFragmentByTag("text_decrypt") != null, "passphrase dialog");
                ShadowBiometricPrompt.reset();
            });
        }
    }
}
