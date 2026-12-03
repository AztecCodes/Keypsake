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
package com.aztec.pgpforandroid.ui.file;

import android.content.ActivityNotFoundException;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.FragmentFileBinding;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.ui.common.FileCardBinder;
import com.aztec.pgpforandroid.ui.common.KeyDropdown;
import com.aztec.pgpforandroid.ui.common.KeyUnlock;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.PassphraseDialogFragment;
import com.aztec.pgpforandroid.ui.common.RecipientPicker;
import com.aztec.pgpforandroid.ui.common.SignatureStatusBinder;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.aztec.pgpforandroid.ui.incoming.IncomingRoute;
import com.aztec.pgpforandroid.ui.incoming.IncomingScreens;

import java.util.List;

/** Encrypt files for one or more recipients and decrypt received files. */
public class FileFragment extends Fragment {

    private static final String REQ_SIGN = "file_sign";
    private static final String REQ_DECRYPT = "file_decrypt";
    /** octet-stream keeps providers from changing the chosen file extension. */
    private static final String MIME_ANY = "application/octet-stream";

    private FragmentFileBinding binding;
    private FileViewModel vm;
    private KeyringViewModel keyring;

    /** Picks the input file. */
    private final ActivityResultLauncher<String[]> pickFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) vm.setFile(uri);
            });
    /** Asks where to save the encrypted file. */
    private final ActivityResultLauncher<String> createEncrypted = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_ANY), uri -> {
                if (uri != null) vm.encrypt(uri);
                else vm.cancelPendingSign();
            });
    /** Asks where to save the decrypted file. */
    private final ActivityResultLauncher<String> createDecrypted = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_ANY), uri -> vm.saveDecryptedTo(uri));

    /** Creates the FileFragment; fragments need a public no-argument constructor. */
    public FileFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentFileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = ViewModels.of(this, FileViewModel.class);
        keyring = ViewModels.shared(this, KeyringViewModel.class);
        bindKeyPickers();

        binding.armor.setChecked(vm.armor);
        binding.armor.setOnCheckedChangeListener((b, checked) -> vm.armor = checked);
        binding.file.choose.setOnClickListener(v -> {
            try {
                pickFile.launch(new String[]{"*/*"});
            } catch (ActivityNotFoundException e) {
                Snackbars.show(this, getString(R.string.no_app_for_files));
            }
        });
        binding.encrypt.setOnClickListener(v -> encrypt());
        binding.decrypt.setOnClickListener(v -> {
            if (requireFile()) vm.prepareDecrypt();
        });

        getChildFragmentManager().setFragmentResultListener(REQ_SIGN, getViewLifecycleOwner(), (k, b) ->
                vm.requestSignedEncrypt(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(REQ_DECRYPT, getViewLifecycleOwner(), (k, b) ->
                vm.decrypt(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        observeViewModel();
        IncomingScreens.observe(this, R.id.nav_files, route -> {
            vm.setFile(route.uri);
            if (route.action == IncomingRoute.Action.DECRYPT_FILE) vm.prepareDecrypt();
        });
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Connects the ViewModel's state and events to the views. */
    private void observeViewModel() {
        vm.file().observe(getViewLifecycleOwner(), f -> FileCardBinder.bind(binding.file, f));
        vm.passphraseNeeded().observe(getViewLifecycleOwner(), e -> {
            KeyInfo key = e.consume();
            if (key != null) KeyUnlock.ask(this, REQ_DECRYPT, key.fingerprint, key.label());
        });
        vm.pickEncryptedOutput().observe(getViewLifecycleOwner(), e -> {
            String name = e.consume();
            if (name != null) createEncrypted.launch(name);
        });
        vm.saveDecrypted().observe(getViewLifecycleOwner(), e -> {
            String name = e.consume();
            if (name != null) createDecrypted.launch(name);
        });
        vm.resultText().observe(getViewLifecycleOwner(), res -> {
            binding.resultText.setVisibility(res == null ? View.GONE : View.VISIBLE);
            if (res != null) binding.resultText.setText(res);
        });
        vm.signature().observe(getViewLifecycleOwner(), s -> SignatureStatusBinder.bind(binding.signature, s));
        vm.busy().observe(getViewLifecycleOwner(), busy -> {
            binding.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            binding.encrypt.setEnabled(!busy);
            binding.decrypt.setEnabled(!busy);
            binding.file.choose.setEnabled(!busy);
        });
        Snackbars.observe(this, vm.messages());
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

    /** Validates and starts encryption (asking for the signer's passphrase first if needed). */
    private void encrypt() {
        if (!requireFile()) return;
        if (vm.recipients == null || vm.recipients.isEmpty()) {
            binding.recipients.recipientLayout.setError(getString(R.string.choose_recipient));
            return;
        }
        if (vm.signer != null) {
            KeyUnlock.ask(this, REQ_SIGN, vm.signer, keyring.labelOf(vm.signer));
        } else {
            vm.requestEncrypt();
        }
    }

    /**
     * @return {@code true} if a file is chosen; otherwise shows a hint
     */
    private boolean requireFile() {
        if (vm.file().getValue() != null) return true;
        Snackbars.show(this, getString(R.string.choose_file_first));
        return false;
    }
}
