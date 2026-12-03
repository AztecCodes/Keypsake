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

import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.util.Consumer;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.ViewOutputBinding;

/** Binds the shared "Result" card (text, signature status, copy/share). */
public final class OutputCard {

    /** Not instantiable. */
    private OutputCard() {
    }

    /**
     * Fills the result card or hides it.
     *
     * @param fragment hosting fragment
     * @param b        binding of {@code view_output.xml}
     * @param out      result, {@code null} hides the card
     * @param onClose  called when the user dismisses the result
     * @param onReplace if not {@code null}, shows "Replace text" which hands the result back to
     *                  the app whose text selection opened this screen
     */
    public static void bind(Fragment fragment, ViewOutputBinding b, @Nullable Output out, Runnable onClose,
                            @Nullable Consumer<String> onReplace) {
        if (out == null) {
            b.getRoot().setVisibility(View.GONE);
            return;
        }
        boolean empty = out.text.isEmpty();
        b.getRoot().setVisibility(View.VISIBLE);
        b.outputText.setText(out.text);
        b.outputText.setVisibility(empty ? View.GONE : View.VISIBLE);
        b.copy.setVisibility(empty ? View.GONE : View.VISIBLE);
        b.share.setVisibility(empty || out.sensitive ? View.GONE : View.VISIBLE);
        SignatureStatusBinder.bind(b.signature, out.signature);
        b.copy.setOnClickListener(v -> ClipboardHelper.copy(fragment, "PGP", out.text, out.sensitive));
        b.share.setOnClickListener(v ->
                ShareHelper.shareText(fragment, fragment.getString(R.string.app_name), out.text));
        b.close.setOnClickListener(v -> onClose.run());
        b.replace.setVisibility(onReplace != null && !empty ? View.VISIBLE : View.GONE);
        if (onReplace != null) b.replace.setOnClickListener(v -> onReplace.accept(out.text));
    }
}
