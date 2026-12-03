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
package com.aztec.pgpforandroid.qr;

/** A scanned QR code can't be used as a key. The {@link Reason} is translated by the UI. */
public class QrCodeException extends IllegalArgumentException {

    /** Why the code was rejected. */
    public enum Reason {
        /** The code only contains a fingerprint ({@code OPENPGP4FPR:}), not the key. */
        FINGERPRINT_ONLY,
        /** The code is unrelated (URL, text, ...). */
        NOT_A_KEY,
        /** The frame structure or compression is broken. */
        DAMAGED,
        /** All frames were received but the checksum does not match. */
        CHECKSUM_MISMATCH,
        /** Created by a newer, incompatible app version. */
        UNSUPPORTED_VERSION,
        /** Decompressed payload exceeds the safety limit. */
        TOO_LARGE
    }

    private final Reason reason;

    /**
     * Creates a new {@code QrCodeException}.
     *
     * @param reason why the code was rejected
     */
    public QrCodeException(Reason reason) {
        super("Invalid key QR code: " + reason);
        this.reason = reason;
    }

    /**
     * Creates a new {@code QrCodeException}.
     *
     * @param reason why the code was rejected
     * @param cause  underlying exception
     */
    public QrCodeException(Reason reason, Throwable cause) {
        super("Invalid key QR code: " + reason, cause);
        this.reason = reason;
    }

    /**
     * Returns why the code was rejected.
     *
     * @return why the code was rejected
     */
    public Reason getReason() {
        return reason;
    }
}
