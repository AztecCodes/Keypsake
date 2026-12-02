package com.aztec.pgpforandroid.ui.qr;

import android.graphics.Bitmap;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

/** Renders QR codes at one pixel per module; display them with filtering off for sharp edges. */
public final class QrRenderer {

    /** Not instantiable. */
    private QrRenderer() {
    }

    /**
     * Renders a QR code for the given text.
     *
     * @param text content (uses alphanumeric mode automatically for Base45 frames)
     * @return black-on-white bitmap with a 4-module quiet zone, error correction level M
     * @throws WriterException if the text doesn't fit into a QR code
     */
    public static Bitmap render(String text) throws WriterException {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 4);
        BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints);
        int w = m.getWidth();
        int h = m.getHeight();
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) pixels[row + x] = m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888);
    }
}
