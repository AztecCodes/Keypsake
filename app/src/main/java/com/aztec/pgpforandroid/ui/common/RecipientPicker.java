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

import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.util.Consumer;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.ViewRecipientsBinding;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Chooses one or more recipients: an "Add recipient" dropdown that offers the keys not chosen
 * yet, and a removable chip per chosen key. Keys are identified by fingerprint, so the selection
 * survives list updates.
 */
public final class RecipientPicker {

    private final ViewRecipientsBinding b;
    private final MaterialAutoCompleteTextView dropdown;
    private final Consumer<List<String>> onChange;
    private final List<KeyInfo> keys = new ArrayList<>();
    /** Keys currently offered in the dropdown, in dropdown order. */
    private final List<KeyInfo> offered = new ArrayList<>();
    private final List<String> selected = new ArrayList<>();

    /**
     * Creates a new {@code RecipientPicker}.
     *
     * @param binding  binding of {@code view_recipients.xml}
     * @param onChange receives the chosen fingerprints after every change
     */
    public RecipientPicker(ViewRecipientsBinding binding, Consumer<List<String>> onChange) {
        this.b = binding;
        this.dropdown = (MaterialAutoCompleteTextView) binding.recipientLayout.getEditText();
        this.onChange = onChange;
        dropdown.setOnItemClickListener((parent, v, position, id) -> {
            if (position >= 0 && position < offered.size()) {
                selected.add(offered.get(position).fingerprint);
                changed();
            }
        });
    }

    /**
     * Replaces the list of keys. Chosen keys that no longer exist are dropped.
     *
     * @param newKeys   keys that can be encrypted to
     * @param preferred fingerprints to choose, e.g. restored from a ViewModel; {@code null} if
     *                  the user hasn't chosen yet, which preselects the first key
     */
    public void setKeys(List<KeyInfo> newKeys, @Nullable List<String> preferred) {
        keys.clear();
        keys.addAll(newKeys);
        List<String> want = new ArrayList<>();
        if (preferred == null) {
            if (!keys.isEmpty()) want.add(keys.get(0).fingerprint);
        } else {
            for (String fp : preferred) if (find(fp) != null && !want.contains(fp)) want.add(fp);
        }
        boolean differs = !want.equals(selected);
        selected.clear();
        selected.addAll(want);
        render();
        if (differs || preferred == null) onChange.accept(selected());
    }

    /**
     * Returns the chosen fingerprints.
     *
     * @return the chosen fingerprints (a copy), possibly empty
     */
    public List<String> selected() {
        return Collections.unmodifiableList(new ArrayList<>(selected));
    }

    /**
     * Shows an error below the dropdown.
     *
     * @param error the message, {@code null} to clear it
     */
    public void setError(@Nullable CharSequence error) {
        b.recipientLayout.setError(error);
    }

    /**
     * Shows a helper text below the dropdown.
     *
     * @param text the text, {@code null} to clear it
     */
    public void setHelperText(@Nullable CharSequence text) {
        b.recipientLayout.setHelperText(text);
    }

    /** Re-renders after the user added or removed a recipient and notifies the listener. */
    private void changed() {
        render();
        b.recipientLayout.setError(null);
        onChange.accept(selected());
    }

    /** Rebuilds the chips and the dropdown entries from the current selection. */
    private void render() {
        b.recipientChips.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(b.getRoot().getContext());
        for (String fp : selected) {
            KeyInfo k = find(fp);
            if (k == null) continue;
            String label = KeyDropdown.label(k);
            Chip chip = (Chip) inflater.inflate(R.layout.item_recipient_chip, b.recipientChips, false);
            chip.setText(label);
            chip.setCloseIconContentDescription(chip.getContext().getString(R.string.remove_recipient, label));
            chip.setOnCloseIconClickListener(v -> {
                selected.remove(fp);
                changed();
            });
            b.recipientChips.addView(chip);
        }
        b.recipientChips.setVisibility(selected.isEmpty() ? View.GONE : View.VISIBLE);

        offered.clear();
        List<String> labels = new ArrayList<>();
        for (KeyInfo k : keys) {
            if (selected.contains(k.fingerprint)) continue;
            offered.add(k);
            labels.add(KeyDropdown.label(k));
        }
        dropdown.setSimpleItems(labels.toArray(new String[0]));
        dropdown.setText("", false);
        b.recipientLayout.setEnabled(!offered.isEmpty());
        b.recipientLayout.setHint(b.getRoot().getContext().getString(
                selected.isEmpty() ? R.string.text_recipient : R.string.add_recipient));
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
}
