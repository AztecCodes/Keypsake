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

import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;

import com.aztec.pgpforandroid.R;
import com.google.android.material.snackbar.Snackbar;

/** Shows short messages as snackbars above the bottom navigation. */
public final class Snackbars {

    /** Not instantiable. */
    private Snackbars() {
    }

    /**
     * Shows a message as snackbar.
     *
     * @param fragment fragment whose view hosts the snackbar
     * @param text     message
     */
    public static void show(Fragment fragment, CharSequence text) {
        View root = fragment.getView();
        if (root == null) return;
        Snackbar bar = Snackbar.make(root, text, text.length() > 60 ? Snackbar.LENGTH_LONG : Snackbar.LENGTH_SHORT);
        View nav = fragment.requireActivity().findViewById(R.id.bottom_nav);
        if (nav != null && nav.getVisibility() == View.VISIBLE) bar.setAnchorView(nav);
        bar.show();
    }

    /**
     * Shows a translatable message.
     *
     * @param fragment fragment whose view hosts the snackbar
     * @param text     message
     */
    public static void show(Fragment fragment, UiText text) {
        show(fragment, text.resolve(fragment.requireContext()));
    }

    /**
     * Shows every message published by a ViewModel while the fragment's view exists.
     *
     * @param fragment the fragment
     * @param messages one-shot messages
     */
    public static void observe(Fragment fragment, LiveData<Event<UiText>> messages) {
        messages.observe(fragment.getViewLifecycleOwner(), event -> {
            UiText text = event.consume();
            if (text != null) show(fragment, text);
        });
    }
}
