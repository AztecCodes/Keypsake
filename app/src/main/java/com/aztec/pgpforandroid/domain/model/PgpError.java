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

/**
 * Reasons why an OpenPGP operation can fail in an expected way.
 *
 * <p>The domain layer only reports the reason; the UI layer maps each value to a translated
 * string resource (see {@code ui.common.ErrorTexts}). The English text here is used for logs and
 * {@link Exception#getMessage()}.
 */
public enum PgpError {
    /** The passphrase does not unlock the private key. */
    WRONG_PASSPHRASE("Wrong passphrase"),
    /** Only a stub of the private key is present (e.g. exported with --export-secret-subkeys). */
    STUB_KEY("The private part of this key is not stored on this device"),
    /** No key with that fingerprint in the keyring. */
    KEY_NOT_FOUND("Key not found"),
    /** The key exists, but only its public part. */
    NO_SECRET_KEY("No private key available for this key"),
    /** Imported data contains no key. */
    NO_KEY_IN_DATA("No OpenPGP key found"),
    /** Imported data is not valid OpenPGP key material. */
    INVALID_KEY_DATA("Invalid key data"),
    /** Imported data exceeds the size limit. */
    IMPORT_TOO_LARGE("File is too large to be a key"),
    /** The key has no valid signing key with private material. */
    CANNOT_SIGN_WITH_KEY("This key can't be used for signing"),
    /** Argument: label of the recipient key. */
    CANNOT_ENCRYPT_TO("The key of %s can't be used for encryption"),
    /** No recipient was chosen. */
    NO_RECIPIENT("Choose a recipient"),
    /** The message is encrypted with a password only. */
    PASSWORD_ENCRYPTED("Password-encrypted messages are not supported"),
    /** Argument: comma separated key IDs the message is encrypted for. */
    NO_MATCHING_KEY("None of your private keys can decrypt this. It is encrypted for key ID(s): %s"),
    /** The data is not an OpenPGP message. */
    NOT_PGP_MESSAGE("This is not a valid OpenPGP message"),
    /** The message is signed but not encrypted. */
    NOT_ENCRYPTED("This message is not encrypted (it may only be signed)"),
    /** The message lacks an integrity check (MDC/AEAD) and is refused. */
    NO_INTEGRITY_PROTECTION("The message has no integrity protection"),
    /** The integrity check failed: the message was modified. */
    INTEGRITY_CHECK_FAILED("Integrity check failed: the message was modified or is corrupted"),
    /** The message structure is broken. */
    CORRUPTED("The message is corrupted"),
    /** The message has no literal data packet. */
    NO_DATA("The message contains no data"),
    /** Verification was requested for an encrypted message. */
    ENCRYPTED_USE_DECRYPT("This message is encrypted, decrypt it to check its signature"),
    /** The text contains no signature. */
    NO_SIGNATURE_FOUND("No OpenPGP signature found"),
    /** A cleartext signed message lacks its signature block. */
    SIGNATURE_BLOCK_MISSING("The signature block is missing"),
    /** The signature data can't be parsed. */
    INVALID_SIGNATURE_DATA("Not a valid OpenPGP signature"),
    /** Low-level encryption error. */
    ENCRYPTION_FAILED("Encryption failed"),
    /** Low-level decryption error. */
    DECRYPTION_FAILED("Decryption failed"),
    /** Low-level signing error. */
    SIGNING_FAILED("Signing failed"),
    /** A document could not be opened for reading. */
    CANNOT_OPEN_FILE("Can't open the file"),
    /** A document could not be opened for writing. */
    CANNOT_WRITE_FILE("Can't write the file"),
    /** Low-level error while changing a key (expiration, passphrase, revocation). */
    KEY_EDIT_FAILED("Changing the key failed");

    private final String englishMessage;

    /**
     * @param englishMessage message used for logs, may contain {@code %s} placeholders
     */
    PgpError(String englishMessage) {
        this.englishMessage = englishMessage;
    }

    /**
     * Formats the English message with the given arguments.
     *
     * @param args values for the {@code %s} placeholders
     * @return the formatted message
     */
    public String format(Object... args) {
        return args.length == 0 ? englishMessage : String.format(englishMessage, args);
    }
}
