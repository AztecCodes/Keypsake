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

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.documents.DocumentInfo;
import com.aztec.pgpforandroid.data.documents.DocumentRepository;
import com.aztec.pgpforandroid.data.documents.FileNames;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.crypto.PgpService;
import com.aztec.pgpforandroid.domain.crypto.UnlockedSigningKey;
import com.aztec.pgpforandroid.domain.model.DecryptionResult;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.SignatureResult;
import com.aztec.pgpforandroid.ui.common.ErrorTexts;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * File encryption/decryption. Files are streamed through the Storage Access Framework, so
 * arbitrarily large files work and no storage permission is required.
 *
 * <p>Decryption first writes to a private temporary file; only after the integrity check
 * succeeded the user is asked where to save it, so no partial or tampered plaintext ends up in
 * shared storage.
 */
public class FileViewModel extends TaskViewModel {

    /** A decrypted temp file together with the decryption result. */
    private static final class Decrypted {
        /** Private temp file with the plaintext. */
        final File file;
        /** File name and signature status. */
        final DecryptionResult result;

        /**
         * @param file   temp file
         * @param result decryption result
         */
        Decrypted(File file, DecryptionResult result) {
            this.file = file;
            this.result = result;
        }
    }

    private final PgpService pgp;
    private final KeyRepository keys;
    private final DocumentRepository documents;
    private final MutableLiveData<DocumentInfo> file = new MutableLiveData<>();
    private final MutableLiveData<Event<KeyInfo>> passphraseNeeded = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> pickEncryptedOutput = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> saveDecrypted = new MutableLiveData<>();
    private final MutableLiveData<Integer> resultText = new MutableLiveData<>();
    private final MutableLiveData<SignatureResult> signature = new MutableLiveData<>();

    /** Chosen recipient fingerprints, {@code null} until the key list was shown (form state). */
    List<String> recipients;
    /** Selected signer, {@code null} = don't sign (form state). */
    String signer;
    /** ASCII armored output (form state). */
    boolean armor;
    /** Passphrase of the signing key while the user picks the output location. */
    private char[] pendingSignPassphrase;
    /** Decrypted plaintext waiting to be saved. */
    private File decryptedTemp;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param pgp       OpenPGP operations
     * @param keys      keyring
     * @param documents document access
     * @param executors threads
     */
    public FileViewModel(PgpService pgp, KeyRepository keys, DocumentRepository documents, AppExecutors executors) {
        super(executors);
        this.pgp = pgp;
        this.keys = keys;
        this.documents = documents;
    }

    /**
     * Returns the chosen input file.
     *
     * @return the chosen input file
     */
    public LiveData<DocumentInfo> file() {
        return file;
    }

    /**
     * Returns the key whose passphrase must be asked for before decrypting.
     *
     * @return key whose passphrase must be asked for before decrypting
     */
    public LiveData<Event<KeyInfo>> passphraseNeeded() {
        return passphraseNeeded;
    }

    /**
     * Returns the suggested file name; the UI asks where to save the encrypted file.
     *
     * @return suggested name; the UI asks where to save the encrypted file
     */
    public LiveData<Event<String>> pickEncryptedOutput() {
        return pickEncryptedOutput;
    }

    /**
     * Returns the suggested file name; the UI asks where to save the decrypted file.
     *
     * @return suggested name; the UI asks where to save the decrypted file
     */
    public LiveData<Event<String>> saveDecrypted() {
        return saveDecrypted;
    }

    /**
     * Returns the string resource describing the last successful operation, or {@code null}.
     *
     * @return string resource describing the last successful operation, or {@code null}
     */
    public LiveData<Integer> resultText() {
        return resultText;
    }

    /**
     * Returns the signature status of the last decrypted file, or {@code null}.
     *
     * @return signature status of the last decrypted file, or {@code null}
     */
    public LiveData<SignatureResult> signature() {
        return signature;
    }

    /**
     * @param uri file chosen by the user
     */
    void setFile(Uri uri) {
        file.setValue(documents.describe(uri));
        resultText.setValue(null);
        signature.setValue(null);
    }

    /**
     * @return suggested name of the encrypted file
     */
    String encryptedName() {
        DocumentInfo f = file.getValue();
        return FileNames.encryptedName(f == null ? "file" : f.name, armor);
    }

    /** Encrypt without signing: ask for the output location right away. */
    void requestEncrypt() {
        cancelPendingSign();
        pickEncryptedOutput.setValue(new Event<>(encryptedName()));
    }

    /**
     * Encrypt and sign: checks the passphrase before asking for the output location, so a typo
     * doesn't leave an empty file behind.
     *
     * @param passphrase signer's passphrase
     */
    void requestSignedEncrypt(char[] passphrase) {
        String fp = signer;
        launch(() -> pgp.unlockSigner(fp, passphrase), ok -> {
            pendingSignPassphrase = passphrase;
            pickEncryptedOutput.setValue(new Event<>(encryptedName()));
        }, e -> {
            Arrays.fill(passphrase, '\0');
            message(ErrorTexts.of(e));
        });
    }

    /**
     * Encrypts the chosen file into {@code output}; deletes the output on failure.
     *
     * @param output document chosen by the user
     */
    void encrypt(Uri output) {
        DocumentInfo in = file.getValue();
        List<String> to = recipients == null ? Collections.emptyList() : new ArrayList<>(recipients);
        char[] pass = pendingSignPassphrase;
        String from = pass != null ? signer : null;
        pendingSignPassphrase = null;
        boolean asciiArmor = armor;
        if (in == null) return;
        resultText.setValue(null);
        signature.setValue(null);
        launch(() -> {
            try (InputStream is = documents.open(in.uri); OutputStream os = documents.create(output)) {
                UnlockedSigningKey s = from != null ? pgp.unlockSigner(from, pass) : null;
                pgp.encrypt(is, os, to, s, asciiArmor, false, in.name);
                return output;
            } catch (Exception e) {
                documents.deleteQuietly(output);
                throw e;
            } finally {
                if (pass != null) Arrays.fill(pass, '\0');
            }
        }, u -> {
            resultText.setValue(R.string.file_encrypted);
            message(R.string.file_encrypted);
        });
    }

    /** Forgets a pending signing passphrase (e.g. the user cancelled the save dialog). */
    void cancelPendingSign() {
        if (pendingSignPassphrase != null) Arrays.fill(pendingSignPassphrase, '\0');
        pendingSignPassphrase = null;
    }

    /** Step 1 of decryption: finds out which key (passphrase) is needed for the chosen file. */
    void prepareDecrypt() {
        DocumentInfo in = file.getValue();
        if (in == null) return;
        launch(() -> {
            try (InputStream is = documents.open(in.uri)) {
                return keys.info(pgp.findDecryptionKey(is));
            }
        }, key -> passphraseNeeded.setValue(new Event<>(key)));
    }

    /**
     * Step 2: decrypts to a private temp file and verifies integrity and signature.
     *
     * @param passphrase passphrase of the matching key; wiped afterwards
     */
    void decrypt(char[] passphrase) {
        DocumentInfo in = file.getValue();
        if (in == null) return;
        resultText.setValue(null);
        signature.setValue(null);
        deleteTemp();
        launch(() -> {
            File tmp = documents.newTempFile();
            try (InputStream is = documents.open(in.uri);
                 OutputStream os = new BufferedOutputStream(new FileOutputStream(tmp))) {
                return new Decrypted(tmp, pgp.decrypt(is, os, passphrase));
            } catch (Exception e) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                throw e;
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, res -> {
            decryptedTemp = res.file;
            SignatureResult sig = res.result.signature;
            signature.setValue(sig.status == SignatureResult.Status.NOT_SIGNED ? null : sig);
            String name = FileNames.safeStoredName(res.result.fileName);
            saveDecrypted.setValue(new Event<>(name != null ? name : FileNames.decryptedName(in.name)));
        });
    }

    /**
     * Step 3: copies the verified plaintext to the location chosen by the user.
     *
     * @param output chosen document, or {@code null} if the user cancelled
     */
    void saveDecryptedTo(Uri output) {
        File tmp = decryptedTemp;
        decryptedTemp = null;
        if (tmp == null) return;
        if (output == null) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            message(R.string.file_save_cancelled);
            return;
        }
        launch(() -> {
            try {
                documents.copy(tmp, output);
                return output;
            } catch (Exception e) {
                documents.deleteQuietly(output);
                throw e;
            } finally {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        }, u -> {
            resultText.setValue(R.string.file_decrypted);
            message(R.string.file_decrypted);
        });
    }

    /** {@inheritDoc} Wipes pending secrets and plaintext. */
    @Override
    protected void onCleared() {
        cancelPendingSign();
        deleteTemp();
    }

    /** Deletes a decrypted temp file that was not saved. */
    private void deleteTemp() {
        if (decryptedTemp != null) {
            //noinspection ResultOfMethodCallIgnored
            decryptedTemp.delete();
            decryptedTemp = null;
        }
    }
}
