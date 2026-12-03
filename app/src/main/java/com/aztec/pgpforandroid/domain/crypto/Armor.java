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

import org.bouncycastle.bcpg.ArmoredOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** ASCII armor and stream helpers shared by the crypto services. */
public final class Armor {

    /** Header of an armored message (encrypted or signed). */
    public static final String BEGIN_MESSAGE = "-----BEGIN PGP MESSAGE-----";
    /** Header of a cleartext signed message. */
    public static final String BEGIN_SIGNED = "-----BEGIN PGP SIGNED MESSAGE-----";
    /** Header of an armored signature block. */
    public static final String BEGIN_SIGNATURE = "-----BEGIN PGP SIGNATURE-----";
    /** Footer of an armored signature block. */
    public static final String END_SIGNATURE = "-----END PGP SIGNATURE-----";

    /** Buffer size used for streaming. */
    static final int BUFFER = 64 * 1024;

    /** Not instantiable. */
    private Armor() {
    }

    /**
     * ASCII-armors binary OpenPGP data without a "Version" header.
     *
     * @param data binary packets (key, signature, message)
     * @return armored text
     * @throws IOException never in practice (in-memory streams)
     */
    public static String armor(byte[] data) throws IOException {
        ByteArrayOutputStream bout = new ByteArrayOutputStream();
        try (ArmoredOutputStream aout = ArmoredOutputStream.builder().clearHeaders().build(bout)) {
            aout.write(data);
        }
        return bout.toString(StandardCharsets.US_ASCII.name());
    }

    /**
     * Wraps a stream so that everything written to it is ASCII armored. Closing the returned
     * stream writes the armor footer but leaves {@code out} open.
     *
     * @param out target stream (owned by the caller)
     * @return armoring stream
     */
    static OutputStream armoredOutput(OutputStream out) {
        return ArmoredOutputStream.builder().clearHeaders().build(nonClosing(out));
    }

    /**
     * Prevents Bouncy Castle from closing the caller's stream.
     *
     * @param out stream owned by the caller
     * @return a wrapper whose {@code close()} only flushes
     */
    static OutputStream nonClosing(OutputStream out) {
        return new FilterOutputStream(out) {
            /** Writes directly (FilterOutputStream would write byte by byte). */
            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                out.write(b, off, len);
            }

            /** Flushes but does not close the underlying stream. */
            @Override
            public void close() throws IOException {
                flush();
            }
        };
    }

    /**
     * Turns pasted text into a stream starting at the armor header, so text before the header
     * (e.g. an email greeting) is ignored.
     *
     * @param text   pasted text
     * @param header the expected armor header
     * @return UTF-8 stream of the armored block
     */
    public static InputStream textStream(String text, String header) {
        String t = text.trim();
        int idx = t.indexOf(header);
        if (idx > 0) t = t.substring(idx);
        return new ByteArrayInputStream(t.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Copies a stream completely.
     *
     * @param in  source
     * @param out target
     * @throws IOException on read/write errors
     */
    public static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[BUFFER];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
    }
}
