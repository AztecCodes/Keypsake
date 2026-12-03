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
package com.aztec.pgpforandroid.ui.qr;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.core.util.Consumer;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** CameraX analyzer that decodes QR codes from the luminance (Y) plane with ZXing. */
final class QrAnalyzer implements ImageAnalysis.Analyzer {

    private final QRCodeReader reader = new QRCodeReader();
    private final Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
    private final Consumer<String> onResult;
    /** Reused buffer for the Y plane. */
    private byte[] buffer;

    /**
     * @param onResult receives the text of every decoded code (on the analysis thread)
     */
    QrAnalyzer(Consumer<String> onResult) {
        this.onResult = onResult;
        hints.put(DecodeHintType.POSSIBLE_FORMATS, Collections.singletonList(BarcodeFormat.QR_CODE));
    }

    /**
     * Tries to decode a QR code in the centered square of the frame (matches the on-screen
     * viewfinder and is faster than the full frame). Always closes the image.
     *
     * @param image camera frame in YUV_420_888
     */
    @Override
    public void analyze(@NonNull ImageProxy image) {
        try {
            ImageProxy.PlaneProxy y = image.getPlanes()[0];
            ByteBuffer buf = y.getBuffer();
            int size = buf.remaining();
            if (buffer == null || buffer.length != size) buffer = new byte[size];
            buf.get(buffer);
            int width = image.getWidth();
            int height = image.getHeight();
            int side = Math.min(width, height);
            PlanarYUVLuminanceSource source = new PlanarYUVLuminanceSource(buffer, y.getRowStride(), height,
                    (width - side) / 2, (height - side) / 2, side, side, false);
            Result result = reader.decode(new BinaryBitmap(new HybridBinarizer(source)), hints);
            onResult.accept(result.getText());
        } catch (ReaderException | IllegalArgumentException ignored) {
            // No (readable) code in this frame.
        } finally {
            reader.reset();
            image.close();
        }
    }
}
