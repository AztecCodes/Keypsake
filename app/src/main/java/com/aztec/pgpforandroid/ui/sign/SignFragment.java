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
package com.aztec.pgpforandroid.ui.sign;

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
import com.aztec.pgpforandroid.databinding.FragmentSignBinding;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.ui.common.ClipboardHelper;
import com.aztec.pgpforandroid.ui.common.FileCardBinder;
import com.aztec.pgpforandroid.ui.common.KeyDropdown;
import com.aztec.pgpforandroid.ui.common.KeyUnlock;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.OutputCard;
import com.aztec.pgpforandroid.ui.common.PassphraseDialogFragment;
import com.aztec.pgpforandroid.ui.common.SignatureStatusBinder;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.aztec.pgpforandroid.ui.incoming.IncomingRoute;
import com.aztec.pgpforandroid.ui.incoming.IncomingScreens;

import java.util.List;

/** Clear-sign / verify text, and create / verify detached signatures for files. */
public class SignFragment extends Fragment {

    private static final String REQ_SIGN_TEXT = "sign_text";
    private static final String REQ_SIGN_FILE = "sign_file";

    private FragmentSignBinding binding;
    private SignViewModel vm;
    private KeyringViewModel keyring;

    /** Picks the file to sign or verify. */
    private final ActivityResultLauncher<String[]> pickData = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) vm.setDataFile(uri);
            });
    /** Picks the detached signature. */
    private final ActivityResultLauncher<String[]> pickSignature = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) vm.setSignatureFile(uri);
            });
    /** Asks where to save a new signature. */
    private final ActivityResultLauncher<String> createSignature = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/octet-stream"), uri -> {
                if (uri != null) vm.signFile(uri);
                else vm.cancelPending();
            });

    /** Creates the SignFragment; fragments need a public no-argument constructor. */
    public SignFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSignBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = ViewModels.of(this, SignViewModel.class);
        keyring = ViewModels.shared(this, KeyringViewModel.class);

        KeyDropdown signer = new KeyDropdown(binding.signerLayout, null, fp -> vm.signer = fp);
        keyring.keys().observe(getViewLifecycleOwner(), keys -> {
            List<KeyInfo> sign = KeyringViewModel.signingKeys(keys);
            signer.setKeys(sign, vm.signer);
            vm.signer = signer.selected();
            binding.signerLayout.setHelperText(sign.isEmpty() ? getString(R.string.no_signing_keys) : null);
        });

        binding.mode.check(vm.fileMode ? R.id.mode_file : R.id.mode_text);
        binding.mode.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            vm.fileMode = id == R.id.mode_file;
            updateMode();
        });
        updateMode();

        binding.sigFile.choose.setText(R.string.sign_choose_signature);
        binding.sigFile.icon.setImageResource(R.drawable.ic_verified);
        binding.dataFile.choose.setOnClickListener(v -> launch(pickData));
        binding.sigFile.choose.setOnClickListener(v -> launch(pickSignature));
        binding.paste.setOnClickListener(v -> paste());
        binding.sign.setOnClickListener(v -> sign());
        binding.verify.setOnClickListener(v -> verify());

        getChildFragmentManager().setFragmentResultListener(REQ_SIGN_TEXT, getViewLifecycleOwner(),
                (k, b) -> vm.signText(input(), b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(REQ_SIGN_FILE, getViewLifecycleOwner(),
                (k, b) -> vm.requestFileSignature(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        observeViewModel();
        IncomingScreens.observe(this, R.id.nav_sign, this::onIncoming);
    }

    /**
     * Shows content shared from another app: verifies signed text, or preselects a detached
     * signature file (the user then picks the signed file).
     *
     * @param route the incoming content
     */
    private void onIncoming(IncomingRoute route) {
        boolean file = route.action == IncomingRoute.Action.VERIFY_SIGNATURE_FILE;
        binding.mode.check(file ? R.id.mode_file : R.id.mode_text);
        vm.fileMode = file;
        updateMode();
        if (file) {
            vm.setSignatureFile(route.uri);
        } else {
            binding.input.setText(route.text);
            vm.verifyText(route.text);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Connects the ViewModel's state and events to the views. */
    private void observeViewModel() {
        vm.pickSignatureOutput().observe(getViewLifecycleOwner(), e -> {
            String name = e.consume();
            if (name != null) createSignature.launch(name);
        });
        vm.output().observe(getViewLifecycleOwner(), out -> {
            OutputCard.bind(this, binding.output, out, vm::clearOutput, IncomingScreens.replaceAction(this));
            if (out != null) binding.scroll.post(() -> {
                if (binding != null) binding.scroll.smoothScrollTo(0, binding.output.getRoot().getTop());
            });
        });
        vm.dataFile().observe(getViewLifecycleOwner(), f -> FileCardBinder.bind(binding.dataFile, f));
        vm.signatureFile().observe(getViewLifecycleOwner(),
                f -> FileCardBinder.bind(binding.sigFile, f, R.string.sign_no_signature));
        vm.fileSignature().observe(getViewLifecycleOwner(),
                s -> SignatureStatusBinder.bind(binding.fileSignature, s));
        vm.busy().observe(getViewLifecycleOwner(), busy -> {
            binding.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            binding.sign.setEnabled(!busy);
            binding.verify.setEnabled(!busy);
        });
        Snackbars.observe(this, vm.messages());
    }

    /** Shows the sections of the selected mode (text or file). */
    private void updateMode() {
        binding.textSection.setVisibility(vm.fileMode ? View.GONE : View.VISIBLE);
        binding.fileSection.setVisibility(vm.fileMode ? View.VISIBLE : View.GONE);
        binding.output.getRoot().setVisibility(
                !vm.fileMode && vm.output().getValue() != null ? View.VISIBLE : View.GONE);
        binding.fileSignature.getRoot().setVisibility(
                vm.fileMode && vm.fileSignature().getValue() != null ? View.VISIBLE : View.GONE);
    }

    /** Validates and asks for the passphrase to sign text or a file. */
    private void sign() {
        if (vm.signer == null) {
            binding.signerLayout.setError(getString(R.string.no_signing_keys));
            return;
        }
        if (vm.fileMode) {
            if (vm.dataFile().getValue() == null) {
                Snackbars.show(this, getString(R.string.choose_file_first));
                return;
            }
            KeyUnlock.ask(this, REQ_SIGN_FILE, vm.signer, keyring.labelOf(vm.signer));
        } else if (requireInput()) {
            KeyUnlock.ask(this, REQ_SIGN_TEXT, vm.signer, keyring.labelOf(vm.signer));
        }
    }

    /** Verifies text or a file/signature pair. */
    private void verify() {
        if (vm.fileMode) {
            if (vm.dataFile().getValue() == null || vm.signatureFile().getValue() == null) {
                Snackbars.show(this, getString(R.string.choose_file_first));
                return;
            }
            vm.verifyFile();
        } else if (requireInput()) {
            vm.verifyText(input());
        }
    }

    /** Replaces the input with the clipboard's text. */
    private void paste() {
        String clip = ClipboardHelper.read(requireContext());
        if (clip == null || clip.isEmpty()) Snackbars.show(this, getString(R.string.clipboard_empty));
        else binding.input.setText(clip);
    }

    /**
     * @param launcher file picker to open
     */
    private void launch(ActivityResultLauncher<String[]> launcher) {
        try {
            launcher.launch(new String[]{"*/*"});
        } catch (ActivityNotFoundException e) {
            Snackbars.show(this, getString(R.string.no_app_for_files));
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
