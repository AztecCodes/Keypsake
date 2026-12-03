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

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.data.documents.DocumentRepository;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.model.ImportResult;
import com.aztec.pgpforandroid.domain.model.KeyInfo;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Activity-scoped list of all keys, shared by every screen so that key pickers update as soon as
 * a key is generated, imported or deleted. Also handles key imports.
 */
public class KeyringViewModel extends TaskViewModel {

    private final KeyRepository keys;
    private final DocumentRepository documents;
    private final MutableLiveData<List<KeyInfo>> keyList = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> imported = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> importCount = new MutableLiveData<>();

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param keys      keyring
     * @param documents document access for file imports
     * @param executors threads
     */
    public KeyringViewModel(KeyRepository keys, DocumentRepository documents, AppExecutors executors) {
        super(executors);
        this.keys = keys;
        this.documents = documents;
        refresh();
    }

    /**
     * Returns all keys.
     *
     * @return all keys
     */
    public LiveData<List<KeyInfo>> keys() {
        return keyList;
    }

    /**
     * Returns the fingerprint of the key after a single-key import (to open its details).
     *
     * @return fingerprint of the key after a single-key import (to open its details)
     */
    public LiveData<Event<String>> imported() {
        return imported;
    }

    /**
     * Returns the number of keys after a successful import (shown as a plural message).
     *
     * @return number of keys after a successful import (shown as a plural message)
     */
    public LiveData<Event<Integer>> importCount() {
        return importCount;
    }

    /** Reloads the key list (e.g. after changes or because keys may have expired). */
    public void refresh() {
        launch(keys::listKeys, keyList::setValue);
    }

    /**
     * Imports keys from a document.
     *
     * @param uri document chosen by the user
     */
    public void importDocument(Uri uri) {
        importFrom(() -> documents.open(uri));
    }

    /**
     * Imports keys from memory (pasted text or a scanned QR code).
     *
     * @param data armored or binary key data
     */
    public void importBytes(byte[] data) {
        importFrom(() -> new ByteArrayInputStream(data));
    }

    /**
     * @param source opens the key data
     */
    private void importFrom(Callable<InputStream> source) {
        launch(() -> {
            try (InputStream in = source.call()) {
                return keys.importKeys(in);
            }
        }, this::onImported);
    }

    /**
     * @param r what was imported
     */
    private void onImported(ImportResult r) {
        importCount.setValue(new Event<>(r.total()));
        List<String> all = r.all();
        if (all.size() == 1) imported.setValue(new Event<>(all.get(0)));
        refresh();
    }

    /**
     * Looks up a key's display label.
     *
     * @param fingerprint fingerprint to look up
     * @return the key's label from the current list, or the fingerprint
     */
    public String labelOf(String fingerprint) {
        List<KeyInfo> list = keyList.getValue();
        if (list != null) for (KeyInfo k : list) if (k.fingerprint.equals(fingerprint)) return k.label();
        return fingerprint;
    }

    /**
     * Filters keys that can be used as encryption recipients.
     *
     * @param all all keys, may be {@code null}
     * @return keys usable as encryption recipients
     */
    public static List<KeyInfo> encryptionKeys(List<KeyInfo> all) {
        List<KeyInfo> out = new ArrayList<>();
        if (all != null) for (KeyInfo k : all) if (k.canEncrypt) out.add(k);
        return out;
    }

    /**
     * Filters key pairs that can sign.
     *
     * @param all all keys, may be {@code null}
     * @return key pairs usable for signing
     */
    public static List<KeyInfo> signingKeys(List<KeyInfo> all) {
        List<KeyInfo> out = new ArrayList<>();
        if (all != null) for (KeyInfo k : all) if (k.canSign) out.add(k);
        return out;
    }
}
