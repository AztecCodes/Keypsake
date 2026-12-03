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

import android.os.Bundle;
import android.text.Editable;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.FragmentCreateKeyBinding;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;

/** Form to generate a new key pair. */
public class CreateKeyFragment extends Fragment {

    private static final KeyType[] TYPES = {KeyType.ED25519, KeyType.RSA_4096, KeyType.RSA_3072, KeyType.RSA_2048};
    private static final int[] TYPE_LABELS = {R.string.key_type_ed25519, R.string.key_type_rsa4096,
            R.string.key_type_rsa3072, R.string.key_type_rsa2048};
    private static final long YEAR = 365L * 24 * 3600;
    private static final long[] EXPIRATIONS = {0, YEAR, 2 * YEAR, 3 * YEAR, 5 * YEAR};
    private static final int[] EXPIRATION_LABELS = {R.string.exp_never, R.string.exp_1y, R.string.exp_2y,
            R.string.exp_3y, R.string.exp_5y};
    private static final int MIN_PASSPHRASE = 8;

    private FragmentCreateKeyBinding binding;
    private CreateKeyViewModel vm;

    /** Creates the CreateKeyFragment; fragments need a public no-argument constructor. */
    public CreateKeyFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentCreateKeyBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = ViewModels.of(this, CreateKeyViewModel.class);
        KeyringViewModel keyring = ViewModels.shared(this, KeyringViewModel.class);

        binding.type.setSimpleItems(labels(TYPE_LABELS));
        binding.type.setOnItemClickListener((p, v, pos, id) -> {
            vm.type = TYPES[pos];
            updateTypeHint();
        });
        binding.expiration.setSimpleItems(labels(EXPIRATION_LABELS));
        binding.expiration.setOnItemClickListener((p, v, pos, id) -> vm.validitySeconds = EXPIRATIONS[pos]);
        binding.type.setText(getString(TYPE_LABELS[indexOf(TYPES, vm.type)]), false);
        binding.expiration.setText(getString(EXPIRATION_LABELS[indexOf(EXPIRATIONS, vm.validitySeconds)]), false);
        updateTypeHint();
        binding.generate.setOnClickListener(v -> submit());

        vm.busy().observe(getViewLifecycleOwner(), busy -> {
            binding.progressGroup.setVisibility(busy ? View.VISIBLE : View.GONE);
            binding.generate.setEnabled(!busy);
            binding.progressText.setText(vm.type == KeyType.ED25519
                    ? R.string.create_generating : R.string.create_generating_rsa);
        });
        Snackbars.observe(this, vm.messages());
        vm.created().observe(getViewLifecycleOwner(), e -> {
            String fp = e.consume();
            if (fp == null) return;
            keyring.refresh();
            Bundle args = new Bundle();
            args.putString(KeysFragment.ARG_FINGERPRINT, fp);
            NavHostFragment.findNavController(this).navigate(R.id.key_details, args,
                    new NavOptions.Builder().setPopUpTo(R.id.create_key, true).build());
        });
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Explains the selected key type below the dropdown. */
    private void updateTypeHint() {
        binding.typeLayout.setHelperText(getString(vm.type == KeyType.ED25519
                ? R.string.key_type_hint_ed25519 : R.string.key_type_hint_rsa));
    }

    /** Validates the form and starts generation. */
    private void submit() {
        String name = text(binding.name.getText()).trim();
        String email = text(binding.email.getText()).trim();
        Editable pass = binding.passphrase.getText();
        binding.nameLayout.setError(null);
        binding.emailLayout.setError(null);
        binding.passphraseLayout.setError(null);
        binding.confirmLayout.setError(null);

        boolean ok = true;
        if (name.isEmpty()) {
            binding.nameLayout.setError(getString(R.string.error_name_required));
            ok = false;
        }
        if (!email.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailLayout.setError(getString(R.string.error_email_invalid));
            ok = false;
        }
        if (pass == null || pass.length() < MIN_PASSPHRASE) {
            binding.passphraseLayout.setError(getString(R.string.error_passphrase_short));
            ok = false;
        } else if (!pass.toString().equals(text(binding.confirm.getText()))) {
            binding.confirmLayout.setError(getString(R.string.error_passphrase_mismatch));
            ok = false;
        }
        if (!ok) return;

        char[] chars = new char[pass.length()];
        pass.getChars(0, pass.length(), chars, 0);
        vm.generate(name, email, chars);
    }

    /**
     * @param ids string resources
     * @return the resolved strings
     */
    private String[] labels(int[] ids) {
        String[] out = new String[ids.length];
        for (int i = 0; i < ids.length; i++) out[i] = getString(ids[i]);
        return out;
    }

    /**
     * @param s text or {@code null}
     * @return the text as string, "" for {@code null}
     */
    private static String text(CharSequence s) {
        return s == null ? "" : s.toString();
    }

    /**
     * @param arr array
     * @param v   value
     * @return index of {@code v}, or 0
     */
    private static int indexOf(KeyType[] arr, KeyType v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return 0;
    }

    /**
     * @param arr array
     * @param v   value
     * @return index of {@code v}, or 0
     */
    private static int indexOf(long[] arr, long v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return 0;
    }
}
