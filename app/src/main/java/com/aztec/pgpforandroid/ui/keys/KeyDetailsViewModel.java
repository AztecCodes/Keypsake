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
package com.aztec.pgpforandroid.ui.keys;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.biometric.PassphraseVault;
import com.aztec.pgpforandroid.data.documents.DocumentRepository;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.crypto.KeyEditor;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.domain.model.RevocationReason;
import com.aztec.pgpforandroid.ui.common.ErrorTexts;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import org.bouncycastle.openpgp.PGPSecretKeyRing;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;
import java.util.concurrent.Callable;

/** State and actions of the key details screen. */
public class KeyDetailsViewModel extends TaskViewModel {

    private final KeyRepository keys;
    private final KeyEditor editor;
    private final DocumentRepository documents;
    private final PassphraseVault vault;
    private final MutableLiveData<KeyInfo> key = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> deleted = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> changed = new MutableLiveData<>();
    private final MutableLiveData<Event<char[]>> biometricPassphrase = new MutableLiveData<>();
    /** Expiration chosen by the user while the passphrase is asked for ({@code null} = never). */
    Date pendingExpiration;
    /** Revocation reason chosen by the user while the passphrase is asked for. */
    RevocationReason pendingRevocation = RevocationReason.RETIRED;
    private String fingerprint;
    /** ASCII armored public key, loaded together with the key info (for copy/share). */
    private volatile String publicArmored;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param keys      keyring
     * @param editor    key editing (expiration, passphrase, revocation)
     * @param documents document access for exports
     * @param vault     passphrases stored for biometric unlock
     * @param executors threads
     */
    public KeyDetailsViewModel(KeyRepository keys, KeyEditor editor, DocumentRepository documents,
                               PassphraseVault vault, AppExecutors executors) {
        super(executors);
        this.keys = keys;
        this.editor = editor;
        this.documents = documents;
        this.vault = vault;
    }

    /**
     * Returns the verified passphrase for turning on biometric unlock; the receiver wipes it.
     *
     * @return fires once the passphrase was checked
     */
    public LiveData<Event<char[]>> biometricPassphrase() {
        return biometricPassphrase;
    }

    /**
     * Returns whether biometric unlock is set up for the shown key.
     *
     * @return {@code true} if a passphrase is stored for it
     */
    boolean biometricEnabled() {
        return vault.has(fingerprint);
    }

    /**
     * Checks the passphrase before biometric unlock is turned on, so a typo isn't stored.
     *
     * @param passphrase the typed passphrase; handed on via {@link #biometricPassphrase()} or
     *                   wiped if wrong
     */
    void verifyForBiometric(char[] passphrase) {
        String fp = fingerprint;
        launch(() -> {
            editor.verifyPassphrase(keys.secretRing(fp), passphrase);
            return passphrase;
        }, ok -> biometricPassphrase.setValue(new Event<>(ok)), e -> {
            Arrays.fill(passphrase, '\0');
            message(ErrorTexts.of(e));
        });
    }

    /** Turns off biometric unlock for the shown key. */
    void disableBiometric() {
        vault.remove(fingerprint);
        message(R.string.biometric_disabled);
    }

    /**
     * Returns an event that fires after the key was changed (so the key list can refresh).
     *
     * @return change events
     */
    public LiveData<Event<Boolean>> changed() {
        return changed;
    }

    /**
     * Returns the shown key.
     *
     * @return the shown key
     */
    public LiveData<KeyInfo> key() {
        return key;
    }

    /**
     * Returns an event that fires after the key was deleted.
     *
     * @return fires after the key was deleted
     */
    public LiveData<Event<Boolean>> deleted() {
        return deleted;
    }

    /**
     * @return the armored public key, or {@code null} while loading
     */
    String publicArmored() {
        return publicArmored;
    }

    /**
     * Loads a key (only once per fingerprint, also across rotation).
     *
     * @param fp fingerprint
     */
    void load(String fp) {
        if (fp.equals(fingerprint) && key.getValue() != null) return;
        fingerprint = fp;
        launch(() -> {
            KeyInfo info = keys.info(fp);
            publicArmored = keys.exportPublicArmored(fp);
            return info;
        }, key::setValue);
    }

    /**
     * @param uri document to write the armored public key to
     */
    void savePublic(Uri uri) {
        String fp = fingerprint;
        launch(() -> {
            write(uri, keys.exportPublicArmored(fp));
            return uri;
        }, u -> message(R.string.saved_public));
    }

    /**
     * @param uri document to write the (passphrase protected) private key backup to
     */
    void backupSecret(Uri uri) {
        String fp = fingerprint;
        launch(() -> {
            write(uri, keys.exportSecretArmored(fp));
            return uri;
        }, u -> message(R.string.saved_backup));
    }

    /**
     * Sets {@link #pendingExpiration} as the new expiration date of the key pair.
     *
     * @param passphrase passphrase of the key; wiped afterwards
     */
    void changeExpiration(char[] passphrase) {
        Date expires = pendingExpiration;
        String fp = fingerprint;
        edit(() -> editor.setExpiration(keys.secretRing(fp), passphrase, expires),
                passphrase, R.string.expiration_changed);
    }

    /**
     * Re-protects the private key with a new passphrase.
     *
     * @param current current passphrase; wiped afterwards
     * @param next    new passphrase; wiped afterwards
     */
    void changePassphrase(char[] current, char[] next) {
        String fp = fingerprint;
        launch(() -> {
            try {
                return keys.updateKeyPair(editor.changePassphrase(keys.secretRing(fp), current, next));
            } finally {
                Arrays.fill(current, '\0');
                Arrays.fill(next, '\0');
            }
        }, done -> {
            // The stored passphrase is outdated now.
            boolean hadBiometric = vault.has(fp);
            vault.remove(fp);
            key.setValue(key.getValue());
            message(hadBiometric ? R.string.passphrase_changed_biometric_off : R.string.passphrase_changed);
        });
    }

    /**
     * Revokes the key with {@link #pendingRevocation} as reason.
     *
     * @param passphrase passphrase of the key; wiped afterwards
     */
    void revoke(char[] passphrase) {
        RevocationReason reason = pendingRevocation;
        String fp = fingerprint;
        edit(() -> editor.revoke(keys.secretRing(fp), passphrase, reason), passphrase, R.string.key_revoked);
    }

    /**
     * Runs a key edit in the background, stores the result and reloads the key.
     *
     * @param change     produces the edited key pair
     * @param passphrase passphrase used by {@code change}; wiped afterwards
     * @param doneText   message shown on success
     */
    private void edit(Callable<PGPSecretKeyRing> change, char[] passphrase, int doneText) {
        String fp = fingerprint;
        launch(() -> {
            try {
                keys.updateKeyPair(change.call());
                publicArmored = keys.exportPublicArmored(fp);
                return keys.info(fp);
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, info -> {
            key.setValue(info);
            changed.setValue(new Event<>(true));
            message(doneText);
        });
    }

    /** Deletes the key from the keyring. */
    void delete() {
        String fp = fingerprint;
        launch(() -> {
            keys.delete(fp);
            vault.remove(fp);
            return true;
        }, ok -> deleted.setValue(new Event<>(true)));
    }

    /**
     * @param uri  target document
     * @param text ASCII text to write
     * @throws IOException      on write errors
     * @throws PgpUserException if the document can't be opened
     */
    private void write(Uri uri, String text) throws IOException, PgpUserException {
        try (OutputStream out = documents.create(uri)) {
            out.write(text.getBytes(StandardCharsets.US_ASCII));
        }
    }
}
