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
package com.aztec.pgpforandroid.ui.common;

import android.content.Intent;

import androidx.fragment.app.Fragment;

/** Opens the system share sheet. */
public final class ShareHelper {

    /** Not instantiable. */
    private ShareHelper() {
    }

    /**
     * Shares text through the system share sheet.
     *
     * @param fragment calling fragment
     * @param subject  subject (used e.g. by email apps)
     * @param text     text to share
     */
    public static void shareText(Fragment fragment, String subject, String text) {
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text);
        fragment.startActivity(Intent.createChooser(send, null));
    }
}
