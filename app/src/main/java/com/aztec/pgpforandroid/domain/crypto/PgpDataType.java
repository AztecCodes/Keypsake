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
package com.aztec.pgpforandroid.domain.crypto;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.bouncycastle.bcpg.ArmoredInputStream;

/**
 * What kind of OpenPGP data a file or text contains, detected from its first bytes. Used to
 * route files and text shared from other apps to the right screen.
 */
public enum PgpDataType {
    /** A public key ({@code .asc}/{@code .key} or binary). */
    PUBLIC_KEY,
    /** A private key (backup). */
    SECRET_KEY,
    /** An encrypted message. */
    ENCRYPTED_MESSAGE,
    /** A signed but not encrypted message ({@code gpg --sign}). */
    SIGNED_MESSAGE,
    /** A cleartext signed text ({@code -----BEGIN PGP SIGNED MESSAGE-----}). */
    CLEARTEXT_SIGNED,
    /** A detached signature ({@code .sig}/{@code .asc}). */
    SIGNATURE,
    /** Anything else (e.g. a normal file or text to encrypt). */
    UNKNOWN;

    /**
     * Detects the type from the beginning of the data.
     *
     * @param head first bytes (a few KB are enough)
     * @param len  number of valid bytes in {@code head}
     * @return the detected type
     */
    public static PgpDataType detect(byte[] head, int len) {
        String text = new String(head, 0, Math.max(0, len), StandardCharsets.ISO_8859_1);
        if (text.contains("-----BEGIN PGP PUBLIC KEY BLOCK-----")) return PUBLIC_KEY;
        if (text.contains("-----BEGIN PGP PRIVATE KEY BLOCK-----")) return SECRET_KEY;
        if (text.contains("-----BEGIN PGP SIGNED MESSAGE-----")) return CLEARTEXT_SIGNED;
        if (text.contains("-----BEGIN PGP SIGNATURE-----")) return SIGNATURE;
        int start = text.indexOf("-----BEGIN PGP MESSAGE-----");
        if (start >= 0) return fromPacket(firstArmoredByte(head, start, len), ENCRYPTED_MESSAGE);
        return len > 0 ? fromPacket(head[0] & 0xFF, UNKNOWN) : UNKNOWN;
    }

    /**
     * Detects the type of pasted or shared text.
     *
     * @param text pasted or shared text
     * @return the detected type
     */
    public static PgpDataType detect(String text) {
        byte[] bytes = text.trim().getBytes(StandardCharsets.UTF_8);
        return detect(bytes, bytes.length);
    }

    /**
     * Classifies binary OpenPGP data by the tag of its first packet.
     *
     * @param first    first byte, or -1 if unknown
     * @param fallback result if it is not an OpenPGP packet header
     * @return the detected type
     */
    private static PgpDataType fromPacket(int first, PgpDataType fallback) {
        if (first < 0 || (first & 0x80) == 0) return fallback;
        int tag = (first & 0x40) != 0 ? first & 0x3F : (first >> 2) & 0x0F;
        switch (tag) {
            case 6:  // public key
                return PUBLIC_KEY;
            case 5:  // secret key
                return SECRET_KEY;
            case 1:  // public-key encrypted session key
            case 3:  // symmetric-key encrypted session key
            case 18: // encrypted and integrity protected data
            case 20: // AEAD encrypted data
                return ENCRYPTED_MESSAGE;
            case 2:  // signature
                return SIGNATURE;
            case 4:  // one-pass signature
            case 8:  // compressed data
            case 11: // literal data
                return SIGNED_MESSAGE;
            default:
                return fallback;
        }
    }

    /**
     * Decodes the first byte inside an ASCII armored block.
     *
     * @param head  data
     * @param start index of the armor header
     * @param len   number of valid bytes
     * @return first decoded byte, or -1
     */
    private static int firstArmoredByte(byte[] head, int start, int len) {
        try (InputStream in = new ArmoredInputStream(new ByteArrayInputStream(head, start, len - start))) {
            return in.read();
        } catch (IOException | RuntimeException e) {
            return -1;
        }
    }
}
