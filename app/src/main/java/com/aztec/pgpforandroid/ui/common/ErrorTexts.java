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

import androidx.annotation.StringRes;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.qr.QrCodeException;

/** Maps domain errors to translated, user-facing texts. */
public final class ErrorTexts {

    /** Not instantiable. */
    private ErrorTexts() {
    }

    /**
     * Converts an exception into a user-facing text.
     *
     * @param error any exception from a background operation
     * @return text to show to the user
     */
    public static UiText of(Throwable error) {
        if (error instanceof PgpUserException) {
            PgpUserException e = (PgpUserException) error;
            return UiText.of(stringFor(e.getError()), e.getArgs());
        }
        if (error instanceof QrCodeException) {
            return UiText.of(stringFor(((QrCodeException) error).getReason()));
        }
        String msg = error.getMessage();
        return UiText.of(R.string.error_generic, msg != null ? msg : error.getClass().getSimpleName());
    }

    /**
     * Maps a domain error to its message.
     *
     * @param error domain error
     * @return its string resource
     */
    @StringRes
    public static int stringFor(PgpError error) {
        switch (error) {
            case WRONG_PASSPHRASE: return R.string.error_wrong_passphrase;
            case STUB_KEY: return R.string.error_stub_key;
            case KEY_NOT_FOUND: return R.string.error_key_not_found;
            case NO_SECRET_KEY: return R.string.error_no_secret_key;
            case NO_KEY_IN_DATA: return R.string.error_no_key_in_data;
            case INVALID_KEY_DATA: return R.string.error_invalid_key_data;
            case IMPORT_TOO_LARGE: return R.string.error_import_too_large;
            case CANNOT_SIGN_WITH_KEY: return R.string.error_cannot_sign_with_key;
            case CANNOT_ENCRYPT_TO: return R.string.error_cannot_encrypt_to;
            case NO_RECIPIENT: return R.string.choose_recipient;
            case PASSWORD_ENCRYPTED: return R.string.error_password_encrypted;
            case NO_MATCHING_KEY: return R.string.error_no_matching_key;
            case NOT_PGP_MESSAGE: return R.string.error_not_pgp_message;
            case NOT_ENCRYPTED: return R.string.error_not_encrypted;
            case NO_INTEGRITY_PROTECTION: return R.string.error_no_integrity_protection;
            case INTEGRITY_CHECK_FAILED: return R.string.error_integrity_check_failed;
            case CORRUPTED: return R.string.error_corrupted;
            case NO_DATA: return R.string.error_no_data;
            case ENCRYPTED_USE_DECRYPT: return R.string.error_encrypted_use_decrypt;
            case NO_SIGNATURE_FOUND: return R.string.error_no_signature_found;
            case SIGNATURE_BLOCK_MISSING: return R.string.error_signature_block_missing;
            case INVALID_SIGNATURE_DATA: return R.string.error_invalid_signature_data;
            case ENCRYPTION_FAILED: return R.string.error_encryption_failed;
            case DECRYPTION_FAILED: return R.string.error_decryption_failed;
            case SIGNING_FAILED: return R.string.error_signing_failed;
            case CANNOT_OPEN_FILE: return R.string.error_cannot_open_file;
            case CANNOT_WRITE_FILE: return R.string.error_cannot_write_file;
            case KEY_EDIT_FAILED: return R.string.error_key_edit_failed;
            default: throw new IllegalArgumentException("No text for " + error);
        }
    }

    /**
     * Maps a QR code rejection reason to its message.
     *
     * @param reason why a QR code was rejected
     * @return its string resource
     */
    @StringRes
    public static int stringFor(QrCodeException.Reason reason) {
        switch (reason) {
            case FINGERPRINT_ONLY: return R.string.qr_error_fingerprint_only;
            case NOT_A_KEY: return R.string.qr_error_not_a_key;
            case CHECKSUM_MISMATCH: return R.string.qr_error_checksum;
            case UNSUPPORTED_VERSION: return R.string.qr_error_version;
            case TOO_LARGE:
            case DAMAGED:
            default: return R.string.qr_error_damaged;
        }
    }
}
