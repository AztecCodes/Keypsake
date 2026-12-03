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

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.crypto.KeyGenerator;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.util.Arrays;

/** Generates keys in the background; survives rotation while RSA generation is running. */
public class CreateKeyViewModel extends TaskViewModel {

    private final KeyGenerator generator;
    private final KeyRepository keys;
    private final MutableLiveData<Event<String>> created = new MutableLiveData<>();

    /** Selected key type (form state). */
    KeyType type = KeyType.ED25519;
    /** Selected lifetime in seconds, 0 = never expires (form state). */
    long validitySeconds = 0;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param generator key generator
     * @param keys      keyring to store the key in
     * @param executors threads
     */
    public CreateKeyViewModel(KeyGenerator generator, KeyRepository keys, AppExecutors executors) {
        super(executors);
        this.generator = generator;
        this.keys = keys;
    }

    /**
     * Returns the fingerprint of the new key once generated.
     *
     * @return fingerprint of the new key once generated
     */
    public LiveData<Event<String>> created() {
        return created;
    }

    /**
     * Generates and stores a key with the current form settings. The passphrase array is wiped
     * afterwards.
     *
     * @param name       user's name
     * @param email      user's email, may be empty
     * @param passphrase passphrase for the private key
     */
    public void generate(String name, String email, char[] passphrase) {
        String userId = KeyInfo.buildUserId(name, email);
        KeyType keyType = type;
        long validity = validitySeconds;
        launch(() -> {
            try {
                return keys.addKeyPair(generator.generate(userId, passphrase, keyType, validity));
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, fp -> created.setValue(new Event<>(fp)));
    }
}
