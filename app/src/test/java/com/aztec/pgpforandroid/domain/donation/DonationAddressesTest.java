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
package com.aztec.pgpforandroid.domain.donation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.bouncycastle.crypto.digests.KeccakDigest;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.Arrays;

/**
 * Checks the donation addresses against their built-in checksums, so that a typo in
 * {@link Coin} fails the build instead of sending donations into the void.
 */
public class DonationAddressesTest {

    // --- Bitcoin: bech32 (BIP173) / bech32m (BIP350)

    private static final String BECH32_CHARS = "qpzry9x8gf2tvdw0s3jn54khce6mua7l";

    private static int polymod(int[] values) {
        int[] gen = {0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3};
        int chk = 1;
        for (int v : values) {
            int top = chk >>> 25;
            chk = (chk & 0x1ffffff) << 5 ^ v;
            for (int i = 0; i < 5; i++) if (((top >>> i) & 1) != 0) chk ^= gen[i];
        }
        return chk;
    }

    /** @return whether {@code address} is a valid mainnet segwit address with a correct checksum */
    private static boolean isValidBitcoinAddress(String address) {
        if (!address.equals(address.toLowerCase()) || !address.startsWith("bc1")) return false;
        String hrp = "bc";
        String data = address.substring(3);
        int[] values = new int[hrp.length() * 2 + 1 + data.length()];
        int n = 0;
        for (char c : hrp.toCharArray()) values[n++] = c >> 5;
        values[n++] = 0;
        for (char c : hrp.toCharArray()) values[n++] = c & 31;
        int[] words = new int[data.length()];
        for (int i = 0; i < data.length(); i++) {
            int w = BECH32_CHARS.indexOf(data.charAt(i));
            if (w < 0) return false;
            words[i] = w;
            values[n++] = w;
        }
        int witnessVersion = words[0];
        int expected = witnessVersion == 0 ? 1 : 0x2bc830a3; // bech32 for v0, bech32m for v1+
        return polymod(values) == expected;
    }

    // --- Monero: base58 in 8-byte blocks, last 4 bytes = Keccak-256 checksum

    private static final String BASE58 = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    /** Decoded bytes per encoded block length. */
    private static final int[] BLOCK_BYTES = {0, -1, 1, 2, -1, 3, 4, 5, -1, 6, 7, 8};

    private static byte[] moneroBase58Decode(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i += 11) {
            String block = s.substring(i, Math.min(i + 11, s.length()));
            int size = BLOCK_BYTES[block.length()];
            if (size < 0) throw new IllegalArgumentException("bad block length");
            BigInteger value = BigInteger.ZERO;
            for (char c : block.toCharArray()) {
                int d = BASE58.indexOf(c);
                if (d < 0) throw new IllegalArgumentException("bad character " + c);
                value = value.multiply(BigInteger.valueOf(58)).add(BigInteger.valueOf(d));
            }
            byte[] raw = value.toByteArray();
            byte[] fixed = new byte[size];
            int copy = Math.min(raw.length, size);
            System.arraycopy(raw, raw.length - copy, fixed, size - copy, copy);
            out.write(fixed, 0, size);
        }
        return out.toByteArray();
    }

    /** @return whether {@code address} decodes and its Keccak-256 checksum matches */
    private static boolean isValidMoneroAddress(String address) {
        byte[] bytes;
        try {
            bytes = moneroBase58Decode(address);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (bytes.length != 69) return false; // prefix + spend key + view key + checksum
        KeccakDigest keccak = new KeccakDigest(256);
        keccak.update(bytes, 0, bytes.length - 4);
        byte[] hash = new byte[32];
        keccak.doFinal(hash, 0);
        return Arrays.equals(Arrays.copyOf(hash, 4), Arrays.copyOfRange(bytes, bytes.length - 4, bytes.length));
    }

    @Test
    public void bitcoinAddressHasValidChecksum() {
        assertTrue(isValidBitcoinAddress(Coin.BITCOIN.address));
    }

    @Test
    public void moneroAddressHasValidChecksum() {
        assertTrue(isValidMoneroAddress(Coin.MONERO.address));
        // Mainnet prefixes: 18 = standard address ("4…"), 42 = subaddress ("8…").
        int prefix = moneroBase58Decode(Coin.MONERO.address)[0];
        assertTrue(prefix == 18 || prefix == 42);
    }

    @Test
    public void checksTheChecksumsForReal() {
        // A single changed character must be detected by both checks.
        String btc = Coin.BITCOIN.address;
        assertFalse(isValidBitcoinAddress(btc.substring(0, 20) + (btc.charAt(20) == 'q' ? 'p' : 'q') + btc.substring(21)));
        String xmr = Coin.MONERO.address;
        assertFalse(isValidMoneroAddress(xmr.substring(0, 40) + (xmr.charAt(40) == 'A' ? 'B' : 'A') + xmr.substring(41)));
        // BIP173 test vector.
        assertTrue(isValidBitcoinAddress("bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4"));
        assertEquals(69, moneroBase58Decode(xmr).length);
    }
}
