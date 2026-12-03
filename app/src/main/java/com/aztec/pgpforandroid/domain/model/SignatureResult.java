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

import java.util.Date;
import java.util.Locale;

/** Outcome of a signature check. */
public final class SignatureResult {

    /** Possible verification outcomes. */
    public enum Status {
        /** The data carried no signature. */
        NOT_SIGNED,
        /** Signature is cryptographically valid and made by a key in the keyring. */
        VALID,
        /** Signature does not match the data (tampered or corrupted). */
        INVALID,
        /** Signed by a key that is not in the keyring, so it can't be checked. */
        UNKNOWN_KEY
    }

    /** The outcome. */
    public final Status status;
    /** Primary user ID of the signer, if known. */
    public final String signer;
    /** Fingerprint of the signer's primary key, if known. */
    public final String signerFingerprint;
    /** Key ID from the signature (hex), if any. */
    public final String keyId;
    /** Signature creation time, if known. */
    public final Date signedAt;
    /** Signer key is revoked or was not valid when signing (signature is still mathematically valid). */
    public final boolean signerKeyNotValid;

    /**
     * Creates a result; use the static factories where possible.
     *
     * @param status            outcome
     * @param signer            signer's user ID or {@code null}
     * @param signerFingerprint signer's fingerprint or {@code null}
     * @param keyId             64-bit key ID from the signature, 0 if unknown
     * @param signedAt          signature time or {@code null}
     * @param signerKeyNotValid signer key revoked/expired
     */
    public SignatureResult(Status status, String signer, String signerFingerprint, long keyId,
                           Date signedAt, boolean signerKeyNotValid) {
        this.status = status;
        this.signer = signer;
        this.signerFingerprint = signerFingerprint;
        this.keyId = keyId == 0 ? null : String.format(Locale.ROOT, "%016X", keyId);
        this.signedAt = signedAt;
        this.signerKeyNotValid = signerKeyNotValid;
    }

    /**
     * Returns a result for unsigned data.
     *
     * @return a result for unsigned data
     */
    public static SignatureResult notSigned() {
        return new SignatureResult(Status.NOT_SIGNED, null, null, 0, null, false);
    }

    /**
     * Creates the result for a signature by an unknown key.
     *
     * @param keyId    key ID found in the signature
     * @param signedAt signature time, may be {@code null}
     * @return a result for a signature by a key that is not in the keyring
     */
    public static SignatureResult unknownKey(long keyId, Date signedAt) {
        return new SignatureResult(Status.UNKNOWN_KEY, null, null, keyId, signedAt, false);
    }

    /**
     * Returns {@code true} if the signature is valid.
     *
     * @return {@code true} if the signature is valid
     */
    public boolean isValid() {
        return status == Status.VALID;
    }
}
