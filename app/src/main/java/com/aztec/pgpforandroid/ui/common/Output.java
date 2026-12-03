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

import androidx.annotation.Nullable;

import com.aztec.pgpforandroid.domain.model.SignatureResult;

/** Result shown in the output card of the text based screens. */
public final class Output {

    /** The resulting text (ciphertext, plaintext or signed text). */
    public final String text;
    /** True if {@link #text} is decrypted plaintext (flagged as sensitive, not shareable). */
    public final boolean sensitive;
    /** Signature status, or {@code null} to hide the status card. */
    @Nullable
    public final SignatureResult signature;

    /**
     * Creates a new {@code Output}.
     *
     * @param text      the text
     * @param sensitive decrypted plaintext
     * @param signature signature status or {@code null}
     */
    public Output(String text, boolean sensitive, @Nullable SignatureResult signature) {
        this.text = text;
        this.sensitive = sensitive;
        this.signature = signature;
    }
}
