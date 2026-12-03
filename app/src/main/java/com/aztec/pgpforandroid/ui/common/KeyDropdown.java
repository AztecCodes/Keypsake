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

import androidx.annotation.Nullable;
import androidx.core.util.Consumer;

import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Exposed dropdown menu for choosing a key. Keys are identified by fingerprint, so the selection
 * survives list updates and works with keys that share a name or have no email address.
 */
public final class KeyDropdown {

    private final TextInputLayout layout;
    private final MaterialAutoCompleteTextView view;
    private final String noneLabel;
    private final Consumer<String> onChange;
    private final List<KeyInfo> keys = new ArrayList<>();
    private String selected;

    /**
     * Creates a new {@code KeyDropdown}.
     *
     * @param layout    a TextInputLayout with the ExposedDropdownMenu style wrapping a
     *                  {@link MaterialAutoCompleteTextView}
     * @param noneLabel if not {@code null}, an extra first entry that selects "no key"
     * @param onChange  receives the selected fingerprint ({@code null} for "no key")
     */
    public KeyDropdown(TextInputLayout layout, @Nullable String noneLabel, Consumer<String> onChange) {
        this.layout = layout;
        this.view = (MaterialAutoCompleteTextView) layout.getEditText();
        this.noneLabel = noneLabel;
        this.onChange = onChange;
        view.setOnItemClickListener((parent, v, position, id) -> {
            int index = noneLabel != null ? position - 1 : position;
            String fp = index >= 0 && index < keys.size() ? keys.get(index).fingerprint : null;
            setSelected(fp, true);
        });
    }

    /**
     * Replaces the list; keeps the selection if the key still exists, otherwise selects the
     * first entry.
     *
     * @param newKeys   keys to offer
     * @param preferred fingerprint to select, e.g. restored from a ViewModel
     */
    public void setKeys(List<KeyInfo> newKeys, @Nullable String preferred) {
        keys.clear();
        keys.addAll(newKeys);
        List<String> labels = new ArrayList<>();
        if (noneLabel != null) labels.add(noneLabel);
        for (KeyInfo k : keys) labels.add(label(k));
        view.setSimpleItems(labels.toArray(new String[0]));
        layout.setEnabled(!labels.isEmpty());

        String want = preferred != null ? preferred : selected;
        if (find(want) == null) want = noneLabel != null || keys.isEmpty() ? null : keys.get(0).fingerprint;
        setSelected(want, !Objects.equals(want, selected));
    }

    /**
     * Returns the selected fingerprint, {@code null} for none.
     *
     * @return the selected fingerprint, {@code null} for none
     */
    @Nullable
    public String selected() {
        return selected;
    }

    /**
     * @param fp     fingerprint to select
     * @param notify whether to call the change listener
     */
    private void setSelected(String fp, boolean notify) {
        selected = fp;
        KeyInfo k = find(fp);
        view.setText(k != null ? label(k) : (noneLabel != null ? noneLabel : ""), false);
        layout.setError(null);
        if (notify && onChange != null) onChange.accept(fp);
    }

    /**
     * @param fp fingerprint or {@code null}
     * @return the key in the current list, or {@code null}
     */
    private KeyInfo find(String fp) {
        if (fp == null) return null;
        for (KeyInfo k : keys) if (k.fingerprint.equals(fp)) return k;
        return null;
    }

    /**
     * Returns the label shown for a key in pickers.
     *
     * @param k a key
     * @return "Name · 1A2B3C4D" (the short key ID tells apart keys with the same name)
     */
    static String label(KeyInfo k) {
        String id = k.keyId();
        String who = !k.name.isEmpty() ? k.name : k.email;
        return who + "  ·  " + id.substring(id.length() - 8);
    }
}
