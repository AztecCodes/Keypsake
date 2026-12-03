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
package com.aztec.pgpforandroid.ui.text;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.FragmentTextBinding;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.ui.common.ClipboardHelper;
import com.aztec.pgpforandroid.ui.common.KeyDropdown;
import com.aztec.pgpforandroid.ui.common.KeyUnlock;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.OutputCard;
import com.aztec.pgpforandroid.ui.common.PassphraseDialogFragment;
import com.aztec.pgpforandroid.ui.common.RecipientPicker;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.aztec.pgpforandroid.ui.incoming.IncomingRoute;
import com.aztec.pgpforandroid.ui.incoming.IncomingScreens;

import java.util.List;

/** Encrypt text for one or more recipients (optionally signed) and decrypt received messages. */
public class TextFragment extends Fragment {

    private static final String REQ_SIGN = "text_sign";
    private static final String REQ_DECRYPT = "text_decrypt";

    private FragmentTextBinding binding;
    private TextViewModel vm;
    private KeyringViewModel keyring;

    /** Creates the TextFragment; fragments need a public no-argument constructor. */
    public TextFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentTextBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = ViewModels.of(this, TextViewModel.class);
        keyring = ViewModels.shared(this, KeyringViewModel.class);
        bindKeyPickers();

        binding.paste.setOnClickListener(v -> paste());
        binding.encrypt.setOnClickListener(v -> encrypt());
        binding.decrypt.setOnClickListener(v -> {
            if (requireInput()) vm.prepareDecrypt(input());
        });

        getChildFragmentManager().setFragmentResultListener(REQ_SIGN, getViewLifecycleOwner(),
                (k, b) -> vm.encrypt(input(), b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(REQ_DECRYPT, getViewLifecycleOwner(),
                (k, b) -> vm.decrypt(input(), b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));

        vm.passphraseNeeded().observe(getViewLifecycleOwner(), e -> {
            KeyInfo key = e.consume();
            if (key != null) KeyUnlock.ask(this, REQ_DECRYPT, key.fingerprint, key.label());
        });
        vm.output().observe(getViewLifecycleOwner(), out -> {
            OutputCard.bind(this, binding.output, out, vm::clearOutput, IncomingScreens.replaceAction(this));
            if (out != null) binding.scroll.post(() -> {
                if (binding != null) binding.scroll.smoothScrollTo(0, binding.output.getRoot().getTop());
            });
        });
        vm.busy().observe(getViewLifecycleOwner(), busy -> {
            binding.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            binding.encrypt.setEnabled(!busy);
            binding.decrypt.setEnabled(!busy);
        });
        Snackbars.observe(this, vm.messages());
        IncomingScreens.observe(this, R.id.nav_text, route -> {
            binding.input.setText(route.text);
            if (route.action == IncomingRoute.Action.DECRYPT_TEXT) vm.prepareDecrypt(route.text);
        });
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Connects the recipient and signer pickers to the key list and the ViewModel. */
    private void bindKeyPickers() {
        RecipientPicker recipients = new RecipientPicker(binding.recipients, fps -> vm.recipients = fps);
        KeyDropdown signer = new KeyDropdown(binding.signerLayout, getString(R.string.sign_with_none),
                fp -> vm.signer = fp);
        keyring.keys().observe(getViewLifecycleOwner(), keys -> {
            List<KeyInfo> enc = KeyringViewModel.encryptionKeys(keys);
            recipients.setKeys(enc, vm.recipients);
            vm.recipients = recipients.selected();
            recipients.setHelperText(enc.isEmpty() ? getString(R.string.no_encryption_keys) : null);
            List<KeyInfo> sign = KeyringViewModel.signingKeys(keys);
            signer.setKeys(sign, vm.signer);
            vm.signer = signer.selected();
            binding.signerLayout.setVisibility(sign.isEmpty() ? View.GONE : View.VISIBLE);
        });
    }

    /** Replaces the input with the clipboard's text. */
    private void paste() {
        String clip = ClipboardHelper.read(requireContext());
        if (clip == null || clip.isEmpty()) Snackbars.show(this, getString(R.string.clipboard_empty));
        else binding.input.setText(clip);
    }

    /** Encrypts directly, or first asks for the signer's passphrase. */
    private void encrypt() {
        if (!requireInput()) return;
        if (vm.recipients == null || vm.recipients.isEmpty()) {
            binding.recipients.recipientLayout.setError(getString(R.string.choose_recipient));
            return;
        }
        if (vm.signer != null) {
            KeyUnlock.ask(this, REQ_SIGN, vm.signer, keyring.labelOf(vm.signer));
        } else {
            vm.encrypt(input(), null);
        }
    }

    /**
     * @return {@code true} if there is input; otherwise shows an error on the field
     */
    private boolean requireInput() {
        boolean ok = !input().trim().isEmpty();
        binding.inputLayout.setError(ok ? null : getString(R.string.text_empty));
        return ok;
    }

    /**
     * @return the current input text
     */
    private String input() {
        return binding.input.getText() == null ? "" : binding.input.getText().toString();
    }
}
