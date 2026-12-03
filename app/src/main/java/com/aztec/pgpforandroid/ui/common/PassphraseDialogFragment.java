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

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.DialogPassphraseBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Asks for a key passphrase. The result is delivered through the Fragment Result API to the
 * parent fragment under the given request key, as a char[] in {@link #RESULT_PASSPHRASE}.
 * Survives rotation; the passphrase is never logged or stored.
 */
public class PassphraseDialogFragment extends DialogFragment {

    /** Bundle key of the result (char[]). */
    public static final String RESULT_PASSPHRASE = "passphrase";
    private static final String ARG_REQUEST = "request";
    private static final String ARG_LABEL = "label";

    /** Required public no-arg constructor (fragments are recreated by the system). */
    public PassphraseDialogFragment() {
    }

    /**
     * Shows the dialog unless it is already showing for the same request.
     *
     * @param parent     fragment that receives the result (via its child fragment manager)
     * @param requestKey result key, also used as fragment tag
     * @param keyLabel   which key is unlocked, shown in the message
     */
    public static void show(Fragment parent, String requestKey, String keyLabel) {
        if (parent.getChildFragmentManager().findFragmentByTag(requestKey) != null) return;
        PassphraseDialogFragment f = new PassphraseDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_REQUEST, requestKey);
        args.putString(ARG_LABEL, keyLabel);
        f.setArguments(args);
        f.show(parent.getChildFragmentManager(), requestKey);
    }

    /**
     * @param savedInstanceState unused
     * @return the dialog with a password field
     */
    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        DialogPassphraseBinding b = DialogPassphraseBinding.inflate(requireActivity().getLayoutInflater());
        String label = requireArguments().getString(ARG_LABEL, "");
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.unlock_title)
                .setMessage(getString(R.string.unlock_message, label))
                .setView(b.getRoot())
                .setPositiveButton(R.string.ok, (d, w) -> deliver(b))
                .setNegativeButton(R.string.cancel, null)
                .create();
        b.passphrase.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_DONE) return false;
            deliver(b);
            dialog.dismiss();
            return true;
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        b.passphrase.requestFocus();
        return dialog;
    }

    /**
     * Sends the passphrase to the parent and clears the text field.
     *
     * @param b dialog binding
     */
    private void deliver(DialogPassphraseBinding b) {
        Editable text = b.passphrase.getText();
        char[] pass = new char[text == null ? 0 : text.length()];
        if (text != null) text.getChars(0, text.length(), pass, 0);
        Bundle result = new Bundle();
        result.putCharArray(RESULT_PASSPHRASE, pass);
        getParentFragmentManager().setFragmentResult(requireArguments().getString(ARG_REQUEST, ""), result);
        if (text != null) text.clear();
    }
}
