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
package com.aztec.pgpforandroid.ui.incoming;

import android.net.Uri;

import androidx.annotation.Nullable;

import com.aztec.pgpforandroid.R;

/** Where incoming content goes and what happens with it there. */
public final class IncomingRoute {

    /** The action to perform with the content. */
    public enum Action {
        /** Import keys (Keys screen). */
        IMPORT_KEY(R.id.nav_keys),
        /** Put text into the input to encrypt it (Text screen). */
        ENCRYPT_TEXT(R.id.nav_text),
        /** Decrypt an encrypted message (Text screen). */
        DECRYPT_TEXT(R.id.nav_text),
        /** Verify signed text (Sign screen). */
        VERIFY_TEXT(R.id.nav_sign),
        /** Select a file to encrypt (Files screen). */
        ENCRYPT_FILE(R.id.nav_files),
        /** Decrypt an encrypted file (Files screen). */
        DECRYPT_FILE(R.id.nav_files),
        /** Use a detached signature for verification (Sign screen, file mode). */
        VERIFY_SIGNATURE_FILE(R.id.nav_sign);

        /** Bottom navigation destination that handles this action. */
        public final int destination;

        /**
         * @param destination navigation destination id
         */
        Action(int destination) {
            this.destination = destination;
        }
    }

    /** What to do. */
    public final Action action;
    /** Text content, or {@code null}. */
    @Nullable
    public final String text;
    /** File content, or {@code null}. */
    @Nullable
    public final Uri uri;

    /**
     * @param action what to do
     * @param text   text or {@code null}
     * @param uri    file or {@code null}
     */
    IncomingRoute(Action action, @Nullable String text, @Nullable Uri uri) {
        this.action = action;
        this.text = text;
        this.uri = uri;
    }
}
