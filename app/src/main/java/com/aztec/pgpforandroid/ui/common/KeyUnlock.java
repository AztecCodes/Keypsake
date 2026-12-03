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
package com.aztec.pgpforandroid.ui.common;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.biometric.PassphraseVault;

import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Cipher;

/**
 * Gets a key's passphrase: with biometric unlock (fingerprint or strong face unlock) if it is
 * set up for the key, otherwise, or if the user prefers, with {@link PassphraseDialogFragment}.
 * Either way the passphrase arrives as a Fragment Result under the request key, as a char[] in
 * {@link PassphraseDialogFragment#RESULT_PASSPHRASE}.
 */
public final class KeyUnlock {

    /** Only strong (class 3) biometrics can unlock Keystore keys. */
    private static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG;

    /** Not instantiable. */
    private KeyUnlock() {
    }

    /**
     * Returns whether the device can use biometric unlock now.
     *
     * @param context any context
     * @return {@code true} if strong biometrics are present and enrolled
     */
    public static boolean available(Context context) {
        return BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /**
     * Asks for the passphrase of a key.
     *
     * @param parent      fragment that receives the result (via its child fragment manager)
     * @param requestKey  result key
     * @param fingerprint the key, {@code null} if unknown (always asks for the passphrase)
     * @param label       which key is unlocked, shown to the user
     */
    public static void ask(Fragment parent, String requestKey, @Nullable String fingerprint, String label) {
        Context context = parent.requireContext();
        PassphraseVault vault = PgpApp.container(context).vault;
        if (fingerprint == null || !vault.has(fingerprint) || !available(context)) {
            PassphraseDialogFragment.show(parent, requestKey, label);
            return;
        }
        Cipher cipher;
        try {
            cipher = vault.decryptCipher(fingerprint);
        } catch (PassphraseVault.InvalidatedException e) {
            Snackbars.show(parent, parent.getString(R.string.biometric_invalidated));
            PassphraseDialogFragment.show(parent, requestKey, label);
            return;
        } catch (GeneralSecurityException e) {
            vault.remove(fingerprint);
            Snackbars.show(parent, parent.getString(R.string.biometric_failed));
            PassphraseDialogFragment.show(parent, requestKey, label);
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(parent, ContextCompat.getMainExecutor(context),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        if (!parent.isAdded()) return;
                        try {
                            char[] pass = vault.decrypt(fingerprint, authenticatedCipher(result, cipher));
                            Bundle bundle = new Bundle();
                            bundle.putCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE, pass);
                            parent.getChildFragmentManager().setFragmentResult(requestKey, bundle);
                        } catch (GeneralSecurityException e) {
                            vault.remove(fingerprint);
                            Snackbars.show(parent, parent.getString(R.string.biometric_failed));
                            PassphraseDialogFragment.show(parent, requestKey, label);
                        }
                    }

                    @Override
                    public void onAuthenticationError(int code, @NonNull CharSequence message) {
                        // "Use passphrase", too many attempts, sensor busy, ...: fall back to typing.
                        if (parent.isAdded() && !cancelled(code)) {
                            PassphraseDialogFragment.show(parent, requestKey, label);
                        }
                    }
                });
        prompt.authenticate(new BiometricPrompt.PromptInfo.Builder()
                        .setTitle(parent.getString(R.string.biometric_prompt_title))
                        .setSubtitle(label)
                        .setNegativeButtonText(parent.getString(R.string.biometric_use_passphrase))
                        .setAllowedAuthenticators(AUTHENTICATORS)
                        .setConfirmationRequired(false)
                        .build(),
                new BiometricPrompt.CryptoObject(cipher));
    }

    /**
     * Turns on biometric unlock for a key: the user confirms with biometrics, then the
     * passphrase is stored encrypted. The passphrase is wiped in every case.
     *
     * @param parent      calling fragment
     * @param fingerprint the key
     * @param label       the key's label
     * @param passphrase  the already verified passphrase
     * @param onDone      called after the passphrase was stored
     */
    public static void enable(Fragment parent, String fingerprint, String label, char[] passphrase, Runnable onDone) {
        Context context = parent.requireContext();
        PassphraseVault vault = PgpApp.container(context).vault;
        Cipher cipher;
        try {
            cipher = vault.encryptCipher();
        } catch (GeneralSecurityException e) {
            Arrays.fill(passphrase, '\0');
            Snackbars.show(parent, parent.getString(R.string.biometric_enable_failed));
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(parent, ContextCompat.getMainExecutor(context),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        try {
                            vault.store(fingerprint, authenticatedCipher(result, cipher), passphrase);
                            if (parent.isAdded()) onDone.run();
                        } catch (GeneralSecurityException e) {
                            if (parent.isAdded()) Snackbars.show(parent, parent.getString(R.string.biometric_enable_failed));
                        } finally {
                            Arrays.fill(passphrase, '\0');
                        }
                    }

                    @Override
                    public void onAuthenticationError(int code, @NonNull CharSequence message) {
                        Arrays.fill(passphrase, '\0');
                        boolean dismissed = cancelled(code) || code == BiometricPrompt.ERROR_NEGATIVE_BUTTON;
                        if (parent.isAdded() && !dismissed) Snackbars.show(parent, message.toString());
                    }
                });
        prompt.authenticate(new BiometricPrompt.PromptInfo.Builder()
                        .setTitle(parent.getString(R.string.biometric_enable_title))
                        .setSubtitle(label)
                        .setNegativeButtonText(parent.getString(R.string.cancel))
                        .setAllowedAuthenticators(AUTHENTICATORS)
                        .setConfirmationRequired(false)
                        .build(),
                new BiometricPrompt.CryptoObject(cipher));
    }

    /**
     * Returns the cipher unlocked by the authentication. If the result doesn't carry it, the
     * cipher passed to the prompt is used; that is safe because the Keystore itself refuses to
     * use the key unless the user just authenticated.
     *
     * @param result   successful authentication
     * @param prompted the cipher passed to the prompt
     * @return the unlocked cipher
     */
    private static Cipher authenticatedCipher(BiometricPrompt.AuthenticationResult result, Cipher prompted) {
        BiometricPrompt.CryptoObject crypto = result.getCryptoObject();
        Cipher cipher = crypto != null ? crypto.getCipher() : null;
        return cipher != null ? cipher : prompted;
    }

    /**
     * @param code BiometricPrompt error code
     * @return {@code true} if the user or the system dismissed the prompt
     */
    private static boolean cancelled(int code) {
        return code == BiometricPrompt.ERROR_USER_CANCELED || code == BiometricPrompt.ERROR_CANCELED;
    }
}
