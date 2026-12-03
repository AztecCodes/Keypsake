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
package com.aztec.pgpforandroid.domain.model;

/** Decrypted or verified text together with its signature status. */
public final class TextResult {

    /** Signature status of the text. */
    public final SignatureResult signature;
    /** The decrypted or signed text. */
    public final String text;

    /**
     * Creates a new {@code TextResult}.
     *
     * @param signature signature status
     * @param text      the text
     */
    public TextResult(SignatureResult signature, String text) {
        this.signature = signature;
        this.text = text;
    }
}
