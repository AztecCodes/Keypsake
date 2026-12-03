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
package com.aztec.pgpforandroid.ui.keys;

import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.Editable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.DialogChangePassphraseBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Asks for the current and a new passphrase (entered twice). Validates in place and delivers
 * both as char arrays through the Fragment Result API to the parent fragment.
 */
public class ChangePassphraseDialogFragment extends DialogFragment {

    /** Request key of the result. */
    public static final String REQUEST_KEY = "change_passphrase";
    /** Result: current passphrase (char[]). */
    public static final String RESULT_CURRENT = "current";
    /** Result: new passphrase (char[]). */
    public static final String RESULT_NEW = "new";
    private static final int MIN_LENGTH = 8;

    /** Creates the ChangePassphraseDialogFragment; fragments need a public no-argument constructor. */
    public ChangePassphraseDialogFragment() {
    }

    /**
     * Shows the dialog unless it is already showing.
     *
     * @param parent fragment that receives the result (via its child fragment manager)
     */
    public static void show(Fragment parent) {
        if (parent.getChildFragmentManager().findFragmentByTag(REQUEST_KEY) != null) return;
        new ChangePassphraseDialogFragment().show(parent.getChildFragmentManager(), REQUEST_KEY);
    }

    /**
     * Builds the dialog; the OK button validates before closing.
     *
     * @param savedInstanceState unused
     * @return the dialog
     */
    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        DialogChangePassphraseBinding b = DialogChangePassphraseBinding.inflate(requireActivity().getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.detail_change_passphrase)
                .setView(b.getRoot())
                .setPositiveButton(R.string.ok, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        // Replace the default click handling so the dialog stays open on validation errors.
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (deliver(b)) dialog.dismiss();
                }));
        return dialog;
    }

    /**
     * Validates the input and sends the result.
     *
     * @param b dialog binding
     * @return {@code true} if valid and delivered
     */
    private boolean deliver(DialogChangePassphraseBinding b) {
        Editable current = b.current.getText();
        Editable next = b.newPassphrase.getText();
        Editable confirm = b.confirm.getText();
        b.newLayout.setError(null);
        b.confirmLayout.setError(null);
        if (next == null || next.length() < MIN_LENGTH) {
            b.newLayout.setError(getString(R.string.error_passphrase_short));
            return false;
        }
        if (confirm == null || !next.toString().equals(confirm.toString())) {
            b.confirmLayout.setError(getString(R.string.error_passphrase_mismatch));
            return false;
        }
        Bundle result = new Bundle();
        result.putCharArray(RESULT_CURRENT, chars(current));
        result.putCharArray(RESULT_NEW, chars(next));
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
        if (current != null) current.clear();
        next.clear();
        confirm.clear();
        return true;
    }

    /**
     * @param text editable text, may be {@code null}
     * @return its characters (empty array for {@code null})
     */
    private static char[] chars(@Nullable Editable text) {
        char[] out = new char[text == null ? 0 : text.length()];
        if (text != null) text.getChars(0, text.length(), out, 0);
        return out;
    }
}
