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

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.documents.DocumentInfo;
import com.aztec.pgpforandroid.databinding.ViewFilePickerBinding;

/** Shows the chosen file in the shared file card ({@code view_file_picker.xml}). */
public final class FileCardBinder {

    /** Not instantiable. */
    private FileCardBinder() {
    }

    /**
     * Shows the chosen file's name and size, or the empty text.
     *
     * @param b        binding of the file card
     * @param file     chosen file, or {@code null}
     * @param emptyRes text shown when no file is chosen
     */
    public static void bind(ViewFilePickerBinding b, @Nullable DocumentInfo file, int emptyRes) {
        if (file == null) {
            b.fileName.setText(emptyRes);
            b.fileSize.setVisibility(View.GONE);
            return;
        }
        String size = Formats.size(b.getRoot().getContext(), file.size);
        b.fileName.setText(file.name);
        b.fileSize.setText(size);
        b.fileSize.setVisibility(size.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /**
     * Same as {@link #bind(ViewFilePickerBinding, DocumentInfo, int)} with the default empty text.
     *
     * @param b    binding of the file card
     * @param file chosen file, or {@code null}
     */
    public static void bind(ViewFilePickerBinding b, @Nullable DocumentInfo file) {
        bind(b, file, R.string.file_none);
    }
}
