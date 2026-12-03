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
package com.aztec.pgpforandroid.ui.sign;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.documents.DocumentInfo;
import com.aztec.pgpforandroid.data.documents.DocumentRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.crypto.PgpService;
import com.aztec.pgpforandroid.domain.crypto.UnlockedSigningKey;
import com.aztec.pgpforandroid.domain.model.SignatureResult;
import com.aztec.pgpforandroid.ui.common.ErrorTexts;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.Output;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/** State and actions of the sign/verify screen. */
public class SignViewModel extends TaskViewModel {

    private final PgpService pgp;
    private final DocumentRepository documents;
    private final MutableLiveData<Output> output = new MutableLiveData<>();
    private final MutableLiveData<DocumentInfo> dataFile = new MutableLiveData<>();
    private final MutableLiveData<DocumentInfo> signatureFile = new MutableLiveData<>();
    private final MutableLiveData<SignatureResult> fileSignature = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> pickSignatureOutput = new MutableLiveData<>();

    /** File mode instead of text mode (form state). */
    boolean fileMode;
    /** Selected signing key (form state). */
    String signer;
    /** Passphrase while the user picks where to save a file signature. */
    private char[] pendingPassphrase;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param pgp       OpenPGP operations
     * @param documents document access
     * @param executors threads
     */
    public SignViewModel(PgpService pgp, DocumentRepository documents, AppExecutors executors) {
        super(executors);
        this.pgp = pgp;
        this.documents = documents;
    }

    /**
     * Returns the result card content (text mode).
     *
     * @return result card content (text mode)
     */
    public LiveData<Output> output() {
        return output;
    }

    /**
     * Returns the file to sign or verify.
     *
     * @return file to sign or verify
     */
    public LiveData<DocumentInfo> dataFile() {
        return dataFile;
    }

    /**
     * Returns the detached signature file to verify against.
     *
     * @return detached signature file to verify against
     */
    public LiveData<DocumentInfo> signatureFile() {
        return signatureFile;
    }

    /**
     * Returns the verification result of the file mode.
     *
     * @return verification result of the file mode
     */
    public LiveData<SignatureResult> fileSignature() {
        return fileSignature;
    }

    /**
     * Returns the suggested file name; the UI asks where to save the signature.
     *
     * @return suggested name; the UI asks where to save the signature
     */
    public LiveData<Event<String>> pickSignatureOutput() {
        return pickSignatureOutput;
    }

    /** Hides the result card. */
    void clearOutput() {
        output.setValue(null);
    }

    /**
     * @param uri file to sign or verify
     */
    void setDataFile(Uri uri) {
        dataFile.setValue(documents.describe(uri));
        fileSignature.setValue(null);
    }

    /**
     * @param uri detached signature file
     */
    void setSignatureFile(Uri uri) {
        signatureFile.setValue(documents.describe(uri));
        fileSignature.setValue(null);
    }

    /**
     * Creates a cleartext signature.
     *
     * @param text       text to sign
     * @param passphrase signer's passphrase; wiped afterwards
     */
    void signText(String text, char[] passphrase) {
        String fp = signer;
        launch(() -> {
            try {
                return pgp.clearSign(text, pgp.unlockSigner(fp, passphrase));
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, signed -> output.setValue(new Output(signed, false, null)));
    }

    /**
     * @param text cleartext signed or inline signed message
     */
    void verifyText(String text) {
        launch(() -> pgp.verifyText(text), r -> output.setValue(new Output(r.text, false, r.signature)));
    }

    /**
     * Checks the passphrase before asking where to save the signature file.
     *
     * @param passphrase signer's passphrase
     */
    void requestFileSignature(char[] passphrase) {
        String fp = signer;
        DocumentInfo f = dataFile.getValue();
        launch(() -> pgp.unlockSigner(fp, passphrase), ok -> {
            pendingPassphrase = passphrase;
            pickSignatureOutput.setValue(new Event<>((f != null ? f.name : "file") + ".asc"));
        }, e -> {
            Arrays.fill(passphrase, '\0');
            message(ErrorTexts.of(e));
        });
    }

    /**
     * Writes a detached, armored signature of the data file; deletes the output on failure.
     *
     * @param out document chosen by the user
     */
    void signFile(Uri out) {
        DocumentInfo in = dataFile.getValue();
        char[] pass = pendingPassphrase;
        pendingPassphrase = null;
        String fp = signer;
        if (in == null || pass == null) return;
        launch(() -> {
            try (InputStream is = documents.open(in.uri); OutputStream os = documents.create(out)) {
                UnlockedSigningKey key = pgp.unlockSigner(fp, pass);
                pgp.signDetached(is, os, key, true);
                return out;
            } catch (Exception e) {
                documents.deleteQuietly(out);
                throw e;
            } finally {
                Arrays.fill(pass, '\0');
            }
        }, u -> message(R.string.sign_signature_saved));
    }

    /** Forgets a pending passphrase (e.g. the user cancelled the save dialog). */
    void cancelPending() {
        if (pendingPassphrase != null) Arrays.fill(pendingPassphrase, '\0');
        pendingPassphrase = null;
    }

    /** Verifies the data file against the signature file. */
    void verifyFile() {
        DocumentInfo data = dataFile.getValue();
        DocumentInfo sig = signatureFile.getValue();
        if (data == null || sig == null) return;
        launch(() -> {
            try (InputStream d = documents.open(data.uri); InputStream s = documents.open(sig.uri)) {
                return pgp.verifyDetached(d, s);
            }
        }, fileSignature::setValue);
    }

    /** {@inheritDoc} Wipes a pending passphrase. */
    @Override
    protected void onCleared() {
        cancelPending();
    }
}
