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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.domain.crypto.KeyGenerator;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class KeyQrCodecTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void base45RoundTrip() {
        assertEquals("BB8", Base45.encode("AB".getBytes()));
        assertEquals("%69 VD92EX0", Base45.encode("Hello!!".getBytes()));
        Random r = new Random(1);
        for (int len = 0; len < 300; len++) {
            byte[] b = new byte[len];
            r.nextBytes(b);
            assertArrayEquals(b, Base45.decode(Base45.encode(b)));
        }
    }

    @Test
    public void multiFrameInAnyOrderWithDuplicates() {
        byte[] data = new byte[2500];
        new Random(7).nextBytes(data);
        List<String> frames = KeyQrCodec.encode(data);
        assertTrue(frames.size() > 1);

        List<String> shuffled = new ArrayList<>(frames);
        shuffled.addAll(frames.subList(0, 2));
        Collections.shuffle(shuffled, new Random(3));
        KeyQrCodec.Assembler a = new KeyQrCodec.Assembler();
        KeyQrCodec.Assembler.Result last = null;
        for (String f : shuffled) {
            last = a.accept(f);
            if (last == KeyQrCodec.Assembler.Result.COMPLETE) break;
        }
        assertEquals(KeyQrCodec.Assembler.Result.COMPLETE, last);
        assertArrayEquals(data, a.payload());
    }

    /** Regression: space is a Base45 character and must survive at frame boundaries. */
    @Test
    public void spacesAtFrameBoundariesArePreserved() {
        int checked = 0;
        for (int seed = 0; seed < 2000 && checked < 5; seed++) {
            byte[] data = new byte[1500];
            new Random(seed).nextBytes(data);
            List<String> frames = KeyQrCodec.encode(data, 200, 200);
            boolean edgeSpace = false;
            for (String f : frames) {
                String chunk = f.split(":", 4)[3];
                edgeSpace |= chunk.startsWith(" ") || chunk.endsWith(" ");
            }
            if (!edgeSpace) continue;
            checked++;
            KeyQrCodec.Assembler a = new KeyQrCodec.Assembler();
            for (String f : frames) a.accept(f);
            assertArrayEquals(data, a.payload());
        }
        assertTrue(checked > 0);
    }

    @Test
    public void switchingToAnotherCodeRestarts() {
        byte[] one = new byte[3000];
        byte[] two = new byte[3000];
        new Random(1).nextBytes(one);
        new Random(2).nextBytes(two);
        List<String> f1 = KeyQrCodec.encode(one);
        List<String> f2 = KeyQrCodec.encode(two);
        KeyQrCodec.Assembler a = new KeyQrCodec.Assembler();
        a.accept(f1.get(0));
        for (String f : f2) a.accept(f);
        assertArrayEquals(two, a.payload());
    }

    @Test
    public void rejectsForeignCodes() {
        KeyQrCodec.Assembler a = new KeyQrCodec.Assembler();
        for (String bad : new String[]{"https://example.org", "OPENPGP4FPR:ABCDEF", "P4A:1/2:XYZ"}) {
            try {
                a.accept(bad);
                fail(bad);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
        assertNull(a.payload());
    }

    @Test
    public void realKeysFitAndSurviveQrRendering() throws Exception {
        char[] pass = "x".toCharArray();
        PGPSecretKeyRing ed = new KeyGenerator().generate("Alice Example <alice@example.org>", pass, KeyType.ED25519, 0);
        PGPSecretKeyRing rsa = new KeyGenerator().generate("Robert Example <robert@example.org>", pass, KeyType.RSA_4096, 0);
        KeyRepository repo = new KeyRepository(tmp.newFolder());
        String edFp = repo.addKeyPair(ed);
        String rsaFp = repo.addKeyPair(rsa);

        byte[] edBytes = repo.exportPublicMinimal(edFp);
        byte[] rsaBytes = repo.exportPublicMinimal(rsaFp);
        String rsaArmored = repo.exportPublicArmored(rsaFp);
        System.out.println("Ed25519 public key: " + edBytes.length + " bytes binary");
        System.out.println("RSA-4096 public key: " + rsaBytes.length + " bytes binary, "
                + rsaArmored.length() + " chars armored");

        List<String> edFrames = KeyQrCodec.encode(edBytes);
        List<String> rsaFrames = KeyQrCodec.encode(rsaBytes);
        System.out.println("Frames: Ed25519=" + edFrames.size() + ", RSA-4096=" + rsaFrames.size());
        assertEquals("Ed25519 key should fit one QR code", 1, edFrames.size());
        assertTrue(rsaFrames.size() >= 4 && rsaFrames.size() <= 8);

        // Render every frame as a real QR code, decode it again and import the key.
        KeyQrCodec.Assembler a = new KeyQrCodec.Assembler();
        int maxVersionModules = 0;
        for (String frame : rsaFrames) {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 4);
            BitMatrix m = new QRCodeWriter().encode(frame, BarcodeFormat.QR_CODE, 0, 0, hints);
            maxVersionModules = Math.max(maxVersionModules, m.getWidth() - 8);
            String decoded = decode(m);
            assertEquals(frame, decoded);
            a.accept(decoded);
        }
        System.out.println("Largest RSA frame: " + maxVersionModules + "x" + maxVersionModules + " modules");
        assertTrue("frames should stay easy to scan", maxVersionModules <= 89); // <= version 18
        assertArrayEquals(rsaBytes, a.payload());

        KeyRepository other = new KeyRepository(tmp.newFolder());
        other.importKeys(new ByteArrayInputStream(a.payload()));
        assertTrue(other.info(rsaFp).canEncrypt);
    }

    private static String decode(BitMatrix m) throws Exception {
        int scale = 4;
        int w = m.getWidth() * scale;
        int h = m.getHeight() * scale;
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                pixels[y * w + x] = m.get(x / scale, y / scale) ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        LuminanceSource src = new RGBLuminanceSource(w, h, pixels);
        // The image is a perfect rendering, not a camera picture. Without PURE_BARCODE, ZXing's
        // finder pattern detector misreads about 4% of such synthetic codes (depending on their
        // content), which made this test fail randomly.
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.PURE_BARCODE, Boolean.TRUE);
        Result r = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(src)), hints);
        return r.getText();
    }
}
