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

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.util.Consumer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.ItemKeyBinding;
import com.aztec.pgpforandroid.domain.model.KeyInfo;

import java.util.Locale;

/** Rows of the key list. */
class KeyAdapter extends ListAdapter<KeyInfo, KeyAdapter.Holder> {

    /** Compares keys by fingerprint (identity) and all displayed values (content). */
    private static final DiffUtil.ItemCallback<KeyInfo> DIFF = new DiffUtil.ItemCallback<KeyInfo>() {
        /** {@inheritDoc} */
        @Override
        public boolean areItemsTheSame(@NonNull KeyInfo a, @NonNull KeyInfo b) {
            return a.fingerprint.equals(b.fingerprint);
        }

        /** {@inheritDoc} */
        @Override
        public boolean areContentsTheSame(@NonNull KeyInfo a, @NonNull KeyInfo b) {
            return a.equals(b);
        }
    };

    private final Consumer<KeyInfo> onClick;

    /**
     * @param onClick called when a row is tapped
     */
    KeyAdapter(Consumer<KeyInfo> onClick) {
        super(DIFF);
        this.onClick = onClick;
    }

    /** {@inheritDoc} */
    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemKeyBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    /** {@inheritDoc} */
    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        KeyInfo k = getItem(position);
        ItemKeyBinding b = h.binding;
        b.name.setText(title(k, b.getRoot().getContext().getString(R.string.no_user_id)));
        b.email.setText(k.email);
        b.email.setVisibility(k.name.isEmpty() || k.email.isEmpty() ? View.GONE : View.VISIBLE);
        b.avatar.setText(initials(k));
        b.keyId.setText(KeyInfo.formatFingerprint(k.keyId()));
        b.badgeType.setText(k.hasSecret ? R.string.badge_key_pair : R.string.badge_public);
        b.badgeAlgorithm.setText(k.algorithm);
        int status = statusText(k);
        b.badgeStatus.setVisibility(status == 0 ? View.GONE : View.VISIBLE);
        if (status != 0) b.badgeStatus.setText(status);
        b.getRoot().setOnClickListener(v -> onClick.accept(k));
    }

    /**
     * @param k        key
     * @param fallback text for keys without user ID
     * @return name, else email, else {@code fallback}
     */
    static String title(KeyInfo k, String fallback) {
        if (!k.name.isEmpty()) return k.name;
        return !k.email.isEmpty() ? k.email : fallback;
    }

    /**
     * @param k key
     * @return "revoked"/"expired" string resource, or 0 if the key is usable
     */
    static int statusText(KeyInfo k) {
        if (k.revoked) return R.string.badge_revoked;
        if (k.expired) return R.string.badge_expired;
        return 0;
    }

    /**
     * @param k key
     * @return up to two initials for the avatar, "?" if there is no user ID
     */
    static String initials(KeyInfo k) {
        String src = !k.name.isEmpty() ? k.name : k.email;
        if (src.isEmpty()) return "?";
        String[] parts = src.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        sb.appendCodePoint(parts[0].codePointAt(0));
        if (parts.length > 1 && !parts[parts.length - 1].isEmpty()) {
            sb.appendCodePoint(parts[parts.length - 1].codePointAt(0));
        }
        return sb.toString().toUpperCase(Locale.getDefault());
    }

    /** Holds the row binding. */
    static final class Holder extends RecyclerView.ViewHolder {
        /** Views of the row. */
        final ItemKeyBinding binding;

        /**
         * @param binding inflated row
         */
        Holder(ItemKeyBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
