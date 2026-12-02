package com.aztec.pgpforandroid.qr;

import java.io.ByteArrayOutputStream;

/**
 * Base45 (RFC 9285). Its alphabet is exactly the QR code "alphanumeric" character set, so the
 * encoder can use the dense alphanumeric mode (5.5 bits per character), which makes Base45 almost
 * as compact as raw binary while staying plain text for every scanner.
 */
public final class Base45 {

    static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:";

    private Base45() {
    }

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

    private static int value(char ch) {
        int v = ALPHABET.indexOf(ch);
        if (v < 0) throw new IllegalArgumentException("Invalid Base45 character: " + ch);
        return v;
    }
}
