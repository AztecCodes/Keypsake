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

import android.content.Context;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.clipboard.ClipboardRepository;

/** Copying to and reading from the clipboard, with user feedback. */
public final class ClipboardHelper {

    /** Not instantiable. */
    private ClipboardHelper() {
    }

    /**
     * Copies text. Sensitive content (decrypted text) is hidden in clipboard previews and
     * cleared after the delay chosen in the settings; a snackbar says when.
     *
     * @param fragment  calling fragment (for context and confirmation snackbar)
     * @param label     clip label
     * @param text      text to copy
     * @param sensitive hide in clipboard previews and clear automatically
     */
    public static void copy(Fragment fragment, String label, String text, boolean sensitive) {
        int seconds = repository(fragment.requireContext()).copy(label, text, sensitive);
        if (seconds > 0) {
            Snackbars.show(fragment, fragment.getString(R.string.copied_clears_in, duration(fragment, seconds)));
        } else if (Build.VERSION.SDK_INT < 33) {
            // Android 13+ shows its own confirmation.
            Snackbars.show(fragment, fragment.getString(R.string.copied));
        }
    }

    /**
     * Reads text from the clipboard.
     *
     * @param context any context
     * @return the clipboard's text, or {@code null} if empty
     */
    @Nullable
    public static String read(Context context) {
        return repository(context).read();
    }

    /**
     * @param context any context
     * @return the app's clipboard repository
     */
    private static ClipboardRepository repository(Context context) {
        return PgpApp.container(context).clipboard;
    }

    /**
     * @param fragment for resources
     * @param seconds  a delay offered in the settings
     * @return its name, e.g. "1 minute"
     */
    private static String duration(Fragment fragment, int seconds) {
        String[] values = fragment.getResources().getStringArray(R.array.clipboard_clear_values);
        String[] names = fragment.getResources().getStringArray(R.array.clipboard_clear_entries);
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(String.valueOf(seconds))) return names[i];
        }
        return fragment.getResources().getQuantityString(R.plurals.seconds, seconds, seconds);
    }
}
