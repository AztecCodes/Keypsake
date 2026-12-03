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

/** Outcome of a decryption, or of reading a signed but unencrypted message. */
public final class DecryptionResult {

    /** File name stored in the message, may be empty. */
    public final String fileName;
    /** Signature status of the message. */
    public final SignatureResult signature;

    /**
     * Creates a new {@code DecryptionResult}.
     *
     * @param fileName  file name stored in the literal data packet, may be {@code null}
     * @param signature signature status
     */
    public DecryptionResult(String fileName, SignatureResult signature) {
        this.fileName = fileName == null ? "" : fileName;
        this.signature = signature;
    }
}
