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
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.DialogPasteKeyBinding;
import com.aztec.pgpforandroid.databinding.FragmentKeysBinding;
import com.aztec.pgpforandroid.databinding.SheetAddKeyBinding;
import com.aztec.pgpforandroid.ui.common.ClipboardHelper;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.aztec.pgpforandroid.ui.qr.ScanFragment;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.nio.charset.StandardCharsets;

/** List of all keys plus the entry points for generating and importing keys. */
public class KeysFragment extends Fragment {

    /** Navigation argument: fingerprint of the key to show. */
    public static final String ARG_FINGERPRINT = "fingerprint";

    private FragmentKeysBinding binding;
    private KeyringViewModel keyring;

    /** Opens the system file picker for key files. */
    private final ActivityResultLauncher<String[]> openKeyFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) keyring.importDocument(uri);
            });

    /** Creates the KeysFragment; fragments need a public no-argument constructor. */
    public KeysFragment() {
    }

    /** {@inheritDoc} Also registers for the QR scanner's result. */
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        keyring = ViewModels.shared(this, KeyringViewModel.class);
        getParentFragmentManager().setFragmentResultListener(ScanFragment.REQUEST_KEY, this, (key, result) -> {
            byte[] data = result.getByteArray(ScanFragment.RESULT_DATA);
            if (data != null) keyring.importBytes(data);
        });
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentKeysBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        KeyAdapter adapter = new KeyAdapter(k -> openDetails(k.fingerprint));
        binding.list.setAdapter(adapter);
        binding.fab.setOnClickListener(v -> showAddSheet());
        binding.list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            /** Shrinks the FAB while scrolling down so it doesn't cover rows. */
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 8) binding.fab.shrink();
                else if (dy < -8) binding.fab.extend();
            }
        });

        keyring.keys().observe(getViewLifecycleOwner(), keys -> {
            adapter.submitList(keys);
            binding.empty.setVisibility(keys.isEmpty() ? View.VISIBLE : View.GONE);
        });
        keyring.busy().observe(getViewLifecycleOwner(),
                busy -> binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE));
        Snackbars.observe(this, keyring.messages());
        keyring.importCount().observe(getViewLifecycleOwner(), e -> {
            Integer n = e.consume();
            if (n != null) Snackbars.show(this, getResources().getQuantityString(R.plurals.import_done, n, n));
        });
        keyring.imported().observe(getViewLifecycleOwner(), e -> {
            String fp = e.consume();
            if (fp != null) openDetails(fp);
        });
    }

    /** {@inheritDoc} Refreshes because keys may have expired in the meantime. */
    @Override
    public void onResume() {
        super.onResume();
        keyring.refresh();
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /**
     * @param fingerprint key to show
     */
    private void openDetails(String fingerprint) {
        Bundle args = new Bundle();
        args.putString(ARG_FINGERPRINT, fingerprint);
        NavHostFragment.findNavController(this).navigate(R.id.action_keys_to_details, args);
    }

    /** Shows the "Add key" options: generate, import file, paste, scan. */
    private void showAddSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        SheetAddKeyBinding b = SheetAddKeyBinding.inflate(getLayoutInflater());
        sheet.setContentView(b.getRoot());
        b.rowGenerate.setOnClickListener(v -> {
            sheet.dismiss();
            NavHostFragment.findNavController(this).navigate(R.id.action_keys_to_create);
        });
        b.rowImportFile.setOnClickListener(v -> {
            sheet.dismiss();
            try {
                openKeyFile.launch(new String[]{"*/*"});
            } catch (ActivityNotFoundException e) {
                Snackbars.show(this, getString(R.string.no_app_for_files));
            }
        });
        b.rowPaste.setOnClickListener(v -> {
            sheet.dismiss();
            showPasteDialog();
        });
        b.rowScan.setOnClickListener(v -> {
            sheet.dismiss();
            NavHostFragment.findNavController(this).navigate(R.id.action_keys_to_scan);
        });
        sheet.show();
    }

    /** Lets the user paste an armored key; pre-filled if the clipboard contains one. */
    private void showPasteDialog() {
        DialogPasteKeyBinding b = DialogPasteKeyBinding.inflate(getLayoutInflater());
        String clip = ClipboardHelper.read(requireContext());
        if (clip != null && clip.contains("-----BEGIN PGP")) b.keyText.setText(clip);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.paste_key_title)
                .setView(b.getRoot())
                .setPositiveButton(R.string.import_action, (d, w) -> {
                    String text = b.keyText.getText() == null ? "" : b.keyText.getText().toString();
                    if (!text.trim().isEmpty()) keyring.importBytes(text.getBytes(StandardCharsets.UTF_8));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
