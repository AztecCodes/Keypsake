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
