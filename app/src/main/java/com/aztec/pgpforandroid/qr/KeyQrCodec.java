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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Transfers a (binary) OpenPGP key through one or more QR codes.
 *
 * <p>Why not a different 2D code? QR already is the highest-capacity symbology that phone cameras
 * read reliably (max. 2953 bytes); Data Matrix (1556), Aztec (1914) and PDF417 (~1100) hold less.
 * An ASCII armored RSA-4096 key (~3.1 KB) therefore doesn't fit into any single common code, and
 * a maximum-size QR (177x177 modules) is hard to scan anyway.
 *
 * <p>Instead the key is
 * <ol>
 *   <li>exported in compact binary form without third-party signatures,</li>
 *   <li>deflate-compressed when that helps,</li>
 *   <li>Base45 encoded (uses the dense QR alphanumeric mode),</li>
 *   <li>split into frames of moderate density that are shown as an animated sequence.</li>
 * </ol>
 * Small keys (e.g. Ed25519) fit into one static code. The scanner collects frames in any order.
 *
 * <p>Frame format: {@code P4A:<index>/<count>:<CRC32 of payload, 8 hex>:<Base45 chunk>}.
 */
public final class KeyQrCodec {

    /** Prefix of every frame. */
    public static final String PREFIX = "P4A:";
    /** Base45 characters per frame; about QR version 15-17 at error correction level M. */
    public static final int DEFAULT_CHARS_PER_FRAME = 600;
    /** Payloads up to this size are shown as a single (somewhat denser) static code. */
    public static final int SINGLE_FRAME_MAX_CHARS = 900;

    private static final int METHOD_RAW = 0;
    private static final int METHOD_DEFLATE = 1;
    private static final int MAX_PAYLOAD = 1024 * 1024;

    /** Not instantiable. */
    private KeyQrCodec() {
    }

    /**
     * Encodes binary data into the texts of the QR frames using the default frame size.
     *
     * @param data the key (binary)
     * @return one text per QR code, in order
     */
    public static List<String> encode(byte[] data) {
        return encode(data, DEFAULT_CHARS_PER_FRAME, SINGLE_FRAME_MAX_CHARS);
    }

    /**
     * Encodes binary data into the texts of the QR frames.
     *
     * @param data           the key (binary)
     * @param charsPerFrame  maximum Base45 characters per frame when splitting
     * @param singleFrameMax payloads up to this many characters are not split
     * @return one text per QR code, in order
     */
    static List<String> encode(byte[] data, int charsPerFrame, int singleFrameMax) {
        byte[] compressed = deflate(data);
        byte[] payload = compressed.length < data.length
                ? prepend(METHOD_DEFLATE, compressed) : prepend(METHOD_RAW, data);
        String id = crcHex(payload);
        String text = Base45.encode(payload);

        int frames = text.length() <= singleFrameMax ? 1 : (text.length() + charsPerFrame - 1) / charsPerFrame;
        int chunk = (text.length() + frames - 1) / frames;
        List<String> out = new ArrayList<>(frames);
        for (int i = 0; i < frames; i++) {
            int start = i * chunk;
            int end = Math.min(text.length(), start + chunk);
            out.add(PREFIX + (i + 1) + "/" + frames + ":" + id + ":" + text.substring(start, end));
        }
        return out;
    }

    /** Collects scanned frames until the payload is complete. Not thread-safe. */
    public static final class Assembler {

        /** Outcome of {@link #accept(String)}. */
        public enum Result {
            /** Frame belongs to the current transfer, more frames needed. */
            PROGRESS,
            /** Frame was already received, nothing changed. */
            IGNORED,
            /** All frames received, {@link #payload()} is available. */
            COMPLETE
        }

        /** Checksum identifying the current transfer. */
        private String id;
        /** Received chunks by index, {@code null} where missing. */
        private String[] parts;
        /** Number of distinct chunks received. */
        private int received;
        /** The reassembled data once complete. */
        private byte[] payload;

        /** Creates an empty assembler. */
        public Assembler() {
        }

        /**
         * Feeds the text of one scanned QR code.
         *
         * @param text decoded QR content
         * @return progress information
         * @throws QrCodeException if the code doesn't contain a key or is damaged
         */
        public Result accept(String text) {
            if (payload != null || text == null) return Result.IGNORED;
            // Don't trim(): space is part of the Base45 alphabet. Only drop line breaks.
            String t = text.replace("\r", "").replace("\n", "");
            String trimmed = t.trim();

            if (trimmed.startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----")) {
                // Plain armored key from other apps (only works for small keys).
                payload = text.trim().getBytes(StandardCharsets.US_ASCII);
                return Result.COMPLETE;
            }
            if (trimmed.toUpperCase(Locale.ROOT).startsWith("OPENPGP4FPR:")) {
                throw new QrCodeException(QrCodeException.Reason.FINGERPRINT_ONLY);
            }
            if (!t.startsWith(PREFIX)) throw new QrCodeException(QrCodeException.Reason.NOT_A_KEY);

            String[] f = t.substring(PREFIX.length()).split(":", 3);
            if (f.length != 3) throw new QrCodeException(QrCodeException.Reason.DAMAGED);
            int[] position = parsePosition(f[0]);
            int index = position[0];
            int count = position[1];
            if (id == null || !id.equals(f[1]) || parts.length != count) {
                // First frame, or the user switched to a different code: start over.
                id = f[1];
                parts = new String[count];
                received = 0;
            }
            if (parts[index - 1] != null) return Result.IGNORED;
            parts[index - 1] = f[2];
            received++;
            if (received < count) return Result.PROGRESS;
            return complete();
        }

        /**
         * @param field "index/count"
         * @return {@code {index, count}}
         * @throws QrCodeException if malformed or out of range
         */
        private static int[] parsePosition(String field) {
            try {
                String[] pos = field.split("/");
                int index = Integer.parseInt(pos[0]);
                int count = Integer.parseInt(pos[1]);
                if (count < 1 || count > 500 || index < 1 || index > count) {
                    throw new QrCodeException(QrCodeException.Reason.DAMAGED);
                }
                return new int[]{index, count};
            } catch (RuntimeException e) {
                if (e instanceof QrCodeException) throw e;
                throw new QrCodeException(QrCodeException.Reason.DAMAGED, e);
            }
        }

        /**
         * Joins all chunks, checks the checksum and unpacks the payload.
         *
         * @return {@link Result#COMPLETE}
         * @throws QrCodeException if the checksum does not match or the data is damaged
         */
        private Result complete() {
            StringBuilder sb = new StringBuilder();
            for (String p : parts) sb.append(p);
            byte[] raw;
            try {
                raw = Base45.decode(sb.toString());
            } catch (IllegalArgumentException e) {
                reset();
                throw new QrCodeException(QrCodeException.Reason.DAMAGED, e);
            }
            if (!crcHex(raw).equals(id)) {
                reset();
                throw new QrCodeException(QrCodeException.Reason.CHECKSUM_MISMATCH);
            }
            payload = unpack(raw);
            return Result.COMPLETE;
        }

        /**
         * Returns the number of distinct frames received for the current transfer.
         *
         * @return number of distinct frames received for the current transfer
         */
        public int received() {
            return received;
        }

        /**
         * Returns the number of frames of the current transfer, 0 before the first frame.
         *
         * @return number of frames of the current transfer, 0 before the first frame
         */
        public int total() {
            return parts == null ? 0 : parts.length;
        }

        /**
         * Returns the transferred data once {@link Result#COMPLETE} was returned, else {@code null}.
         *
         * @return the transferred data once {@link Result#COMPLETE} was returned, else {@code null}
         */
        public byte[] payload() {
            return payload;
        }

        /** Discards all received frames. */
        public void reset() {
            id = null;
            parts = null;
            received = 0;
            payload = null;
        }
    }

    /**
     * Removes the method byte and decompresses if needed.
     *
     * @param raw payload with method byte
     * @return the original data
     * @throws QrCodeException if empty, damaged or of an unknown version
     */
    private static byte[] unpack(byte[] raw) {
        if (raw.length < 1) throw new QrCodeException(QrCodeException.Reason.DAMAGED);
        byte[] body = new byte[raw.length - 1];
        System.arraycopy(raw, 1, body, 0, body.length);
        switch (raw[0]) {
            case METHOD_RAW:
                return body;
            case METHOD_DEFLATE:
                return inflate(body);
            default:
                throw new QrCodeException(QrCodeException.Reason.UNSUPPORTED_VERSION);
        }
    }

    /**
     * @param b    first byte
     * @param data remaining bytes
     * @return {@code b} followed by {@code data}
     */
    private static byte[] prepend(int b, byte[] data) {
        byte[] out = new byte[data.length + 1];
        out[0] = (byte) b;
        System.arraycopy(data, 0, out, 1, data.length);
        return out;
    }

    /**
     * @param data bytes
     * @return CRC32 as 8 upper-case hex digits (valid QR alphanumeric characters)
     */
    private static String crcHex(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data, 0, data.length);
        return String.format(Locale.ROOT, "%08X", crc.getValue());
    }

    /**
     * @param data bytes
     * @return raw deflate (no zlib header) at best compression
     */
    private static byte[] deflate(byte[] data) {
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
        try {
            d.setInput(data);
            d.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
            byte[] buf = new byte[4096];
            while (!d.finished()) out.write(buf, 0, d.deflate(buf));
            return out.toByteArray();
        } finally {
            d.end();
        }
    }

    /**
     * @param data raw deflate data
     * @return decompressed bytes
     * @throws QrCodeException if damaged or larger than 1 MiB
     */
    private static byte[] inflate(byte[] data) {
        Inflater inf = new Inflater(true);
        try {
            inf.setInput(data);
            ByteArrayOutputStream out = new ByteArrayOutputStream(data.length * 2);
            byte[] buf = new byte[4096];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) {
                    throw new QrCodeException(QrCodeException.Reason.DAMAGED);
                }
                out.write(buf, 0, n);
                if (out.size() > MAX_PAYLOAD) throw new QrCodeException(QrCodeException.Reason.TOO_LARGE);
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            throw new QrCodeException(QrCodeException.Reason.DAMAGED, e);
        } finally {
            inf.end();
        }
    }
}
