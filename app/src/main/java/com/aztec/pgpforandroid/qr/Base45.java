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

import java.io.ByteArrayOutputStream;

/**
 * Base45 encoding (RFC 9285). Its alphabet is exactly the QR code "alphanumeric" character set, so
 * the QR encoder can use the dense alphanumeric mode (5.5 bits per character). That makes Base45
 * almost as compact as raw binary while staying plain text for every scanner.
 */
public final class Base45 {

    /** The 45 characters, in value order. */
    static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:";

    /** Not instantiable. */
    private Base45() {
    }

    /**
     * Encodes bytes: every 2 bytes become 3 characters, a trailing single byte becomes 2.
     *
     * @param data bytes to encode
     * @return Base45 text
     */
    public static String encode(byte[] data) {
        StringBuilder sb = new StringBuilder((data.length + 1) / 2 * 3);
        int i = 0;
        for (; i + 1 < data.length; i += 2) {
            int n = ((data[i] & 0xFF) << 8) | (data[i + 1] & 0xFF);
            sb.append(ALPHABET.charAt(n % 45));
            sb.append(ALPHABET.charAt((n / 45) % 45));
            sb.append(ALPHABET.charAt(n / 2025));
        }
        if (i < data.length) {
            int n = data[i] & 0xFF;
            sb.append(ALPHABET.charAt(n % 45));
            sb.append(ALPHABET.charAt(n / 45));
        }
        return sb.toString();
    }

    /**
     * Decodes Base45 text.
     *
     * @param text Base45 text
     * @return the decoded bytes
     * @throws IllegalArgumentException if the text is not valid Base45
     */
    public static byte[] decode(String text) {
        int len = text.length();
        if (len % 3 == 1) throw new IllegalArgumentException("Invalid Base45 length");
        ByteArrayOutputStream out = new ByteArrayOutputStream(len / 3 * 2 + 1);
        for (int i = 0; i < len; i += 3) {
            int c = value(text.charAt(i));
            int d = value(text.charAt(i + 1));
            if (i + 2 < len) {
                int n = c + d * 45 + value(text.charAt(i + 2)) * 2025;
                if (n > 0xFFFF) throw new IllegalArgumentException("Invalid Base45 data");
                out.write(n >> 8);
                out.write(n & 0xFF);
            } else {
                int n = c + d * 45;
                if (n > 0xFF) throw new IllegalArgumentException("Invalid Base45 data");
                out.write(n);
            }
        }
        return out.toByteArray();
    }

    /**
     * @param ch a Base45 character
     * @return its value 0-44
     * @throws IllegalArgumentException for characters outside the alphabet
     */
    private static int value(char ch) {
        int v = ALPHABET.indexOf(ch);
        if (v < 0) throw new IllegalArgumentException("Invalid Base45 character: " + ch);
        return v;
    }
}
