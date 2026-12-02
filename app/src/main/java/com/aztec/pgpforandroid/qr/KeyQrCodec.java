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
 * An ASCII armored RSA-4096 key (~3.2 KB+) therefore doesn't fit into any single common code, and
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

    public static final String PREFIX = "P4A:";
    /** Base45 characters per frame; ~QR version 15-17 at error correction level M. */
    public static final int DEFAULT_CHARS_PER_FRAME = 600;
    /** Payloads up to this size are shown as a single (somewhat denser) static code. */
    public static final int SINGLE_FRAME_MAX_CHARS = 900;

    private static final int METHOD_RAW = 0;
    private static final int METHOD_DEFLATE = 1;
    private static final int MAX_PAYLOAD = 1024 * 1024;

    private KeyQrCodec() {
    }

    /** Encodes binary data into the texts of the QR frames. */
    public static List<String> encode(byte[] data) {
        return encode(data, DEFAULT_CHARS_PER_FRAME, SINGLE_FRAME_MAX_CHARS);
    }

    static List<String> encode(byte[] data, int charsPerFrame, int singleFrameMax) {
        byte[] compressed = deflate(data);
        byte[] payload;
        if (compressed.length < data.length) {
            payload = prepend(METHOD_DEFLATE, compressed);
        } else {
            payload = prepend(METHOD_RAW, data);
        }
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

        public enum Result {
            /** Frame belongs to the current transfer, more frames needed. */
            PROGRESS,
            /** Frame was already received or is unrelated, nothing changed. */
            IGNORED,
            /** All frames received, {@link #payload()} is available. */
            COMPLETE
        }

        private String id;
        private String[] parts;
        private int received;
        private byte[] payload;

        /**
         * Feeds the text of one scanned QR code.
         *
         * @throws IllegalArgumentException if the code doesn't contain a key or is corrupted
         */
        public Result accept(String text) {
            if (payload != null) return Result.IGNORED;
            if (text == null) return Result.IGNORED;
            // Don't trim(): space is part of the Base45 alphabet. Only drop line breaks.
            String t = text.replace("\r", "").replace("\n", "");

            if (t.trim().startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----")) {
                t = text.trim();
                // Plain armored key from other apps (only works for small keys).
                payload = t.getBytes(StandardCharsets.US_ASCII);
                return Result.COMPLETE;
            }
            if (t.trim().toUpperCase(Locale.ROOT).startsWith("OPENPGP4FPR:")) {
                throw new IllegalArgumentException("This QR code only contains a fingerprint, not the key itself. "
                        + "Ask the owner to show the key's QR code from this app.");
            }
            if (!t.startsWith(PREFIX)) {
                throw new IllegalArgumentException("This QR code doesn't contain an OpenPGP key.");
            }

            String[] f = t.substring(PREFIX.length()).split(":", 3);
            if (f.length != 3) throw new IllegalArgumentException("Damaged key QR code");
            String[] pos = f[0].split("/");
            int index;
            int count;
            try {
                index = Integer.parseInt(pos[0]);
                count = Integer.parseInt(pos[1]);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Damaged key QR code");
            }
            if (count < 1 || count > 500 || index < 1 || index > count) {
                throw new IllegalArgumentException("Damaged key QR code");
            }
            String frameId = f[1];

            if (id == null || !id.equals(frameId) || parts.length != count) {
                // First frame, or the user switched to a different code: start over.
                id = frameId;
                parts = new String[count];
                received = 0;
            }
            if (parts[index - 1] != null) return Result.IGNORED;
            parts[index - 1] = f[2];
            received++;
            if (received < count) return Result.PROGRESS;

            StringBuilder sb = new StringBuilder();
            for (String p : parts) sb.append(p);
            byte[] raw = Base45.decode(sb.toString());
            if (!crcHex(raw).equals(id)) {
                reset();
                throw new IllegalArgumentException("Checksum mismatch, please scan again");
            }
            payload = unpack(raw);
            return Result.COMPLETE;
        }

        public int received() {
            return received;
        }

        public int total() {
            return parts == null ? 0 : parts.length;
        }

        /** The transferred data once {@link Result#COMPLETE} was returned. */
        public byte[] payload() {
            return payload;
        }

        public void reset() {
            id = null;
            parts = null;
            received = 0;
            payload = null;
        }
    }

    // ------------------------------------------------------------------------------------------

    private static byte[] unpack(byte[] raw) {
        if (raw.length < 1) throw new IllegalArgumentException("Empty key QR code");
        byte[] body = new byte[raw.length - 1];
        System.arraycopy(raw, 1, body, 0, body.length);
        switch (raw[0]) {
            case METHOD_RAW:
                return body;
            case METHOD_DEFLATE:
                return inflate(body);
            default:
                throw new IllegalArgumentException("Unsupported key QR code version");
        }
    }

    private static byte[] prepend(int b, byte[] data) {
        byte[] out = new byte[data.length + 1];
        out[0] = (byte) b;
        System.arraycopy(data, 0, out, 1, data.length);
        return out;
    }

    private static String crcHex(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data, 0, data.length);
        return String.format(Locale.ROOT, "%08X", crc.getValue());
    }

    private static byte[] deflate(byte[] data) {
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
        try {
            d.setInput(data);
            d.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
            byte[] buf = new byte[4096];
            while (!d.finished()) {
                int n = d.deflate(buf);
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            d.end();
        }
    }

    private static byte[] inflate(byte[] data) {
        Inflater inf = new Inflater(true);
        try {
            inf.setInput(data);
            ByteArrayOutputStream out = new ByteArrayOutputStream(data.length * 2);
            byte[] buf = new byte[4096];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) {
                    throw new IllegalArgumentException("Damaged key QR code");
                }
                out.write(buf, 0, n);
                if (out.size() > MAX_PAYLOAD) throw new IllegalArgumentException("Key QR code too large");
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            throw new IllegalArgumentException("Damaged key QR code", e);
        } finally {
            inf.end();
        }
    }
}
