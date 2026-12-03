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
package com.aztec.pgpforandroid.di;

import android.content.Context;

import com.aztec.pgpforandroid.data.biometric.KeystoreKeySource;
import com.aztec.pgpforandroid.data.biometric.PassphraseVault;
import com.aztec.pgpforandroid.data.clipboard.ClipboardRepository;
import com.aztec.pgpforandroid.data.documents.DocumentRepository;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.data.settings.SettingsRepository;
import com.aztec.pgpforandroid.domain.crypto.KeyEditor;
import com.aztec.pgpforandroid.domain.crypto.KeyGenerator;
import com.aztec.pgpforandroid.domain.crypto.PgpService;

import java.io.File;

/**
 * Manual dependency injection: creates every app-wide object once and hands it to the
 * ViewModels (see {@code ui.common.ViewModels}). Replaces singletons and lets tests swap parts.
 */
public final class AppContainer {

    /** The keyring. */
    public final KeyRepository keys;
    /** OpenPGP operations on the keyring. */
    public final PgpService pgp;
    /** Key generation. */
    public final KeyGenerator keyGenerator;
    /** Expiration, passphrase and revocation changes. */
    public final KeyEditor keyEditor;
    /** User documents and temp files. */
    public final DocumentRepository documents;
    /** Language and theme. */
    public final SettingsRepository settings;
    /** Passphrases stored for biometric unlock. */
    public final PassphraseVault vault;
    /** Clipboard with auto-clear of sensitive text. */
    public final ClipboardRepository clipboard;
    /** Background and main thread executors. */
    public final AppExecutors executors;

    /**
     * Builds the object graph.
     *
     * @param context application context
     */
    public AppContainer(Context context) {
        Context app = context.getApplicationContext();
        keys = new KeyRepository(new File(app.getFilesDir(), "keyring"));
        pgp = new PgpService(keys);
        keyGenerator = new KeyGenerator();
        keyEditor = new KeyEditor();
        documents = new DocumentRepository(app);
        settings = new SettingsRepository(app);
        clipboard = new ClipboardRepository(app, settings);
        vault = new PassphraseVault(app, new KeystoreKeySource());
        executors = new AppExecutors();
    }
}
