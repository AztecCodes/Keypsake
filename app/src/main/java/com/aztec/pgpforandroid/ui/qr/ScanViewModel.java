package com.aztec.pgpforandroid.ui.qr;

import androidx.lifecycle.ViewModel;

import com.aztec.pgpforandroid.qr.KeyQrCodec;

/** Keeps the collected QR frames across rotation. */
public class ScanViewModel extends ViewModel {

    /** Collects the frames. */
    final KeyQrCodec.Assembler assembler = new KeyQrCodec.Assembler();
    /** The key was complete and handed over. */
    boolean done;

    /** Creates an empty scan state. */
    public ScanViewModel() {
    }
}
