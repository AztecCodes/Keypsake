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
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.documents.FileNames;
import com.aztec.pgpforandroid.databinding.DialogRevokeBinding;
import com.aztec.pgpforandroid.databinding.FragmentKeyDetailsBinding;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.RevocationReason;
import com.aztec.pgpforandroid.ui.common.ClipboardHelper;
import com.aztec.pgpforandroid.ui.common.Formats;
import com.aztec.pgpforandroid.ui.common.KeyUnlock;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.PassphraseDialogFragment;
import com.aztec.pgpforandroid.ui.common.ShareHelper;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Date;
import java.util.Locale;

/** Shows a key and lets the user share, export, back up or delete it. */
public class KeyDetailsFragment extends Fragment {

    private static final String REQ_EXPIRATION = "details_expiration";
    private static final String REQ_BIOMETRIC = "details_biometric";
    private static final String REQ_REVOKE = "details_revoke";
    private static final long YEAR_MS = 365L * 24 * 3600 * 1000;
    /** Expiration choices in years from today; 0 = never. */
    private static final int[] EXPIRATION_YEARS = {1, 2, 3, 5, 0};
    private static final int[] EXPIRATION_LABELS = {R.string.exp_1y, R.string.exp_2y, R.string.exp_3y,
            R.string.exp_5y, R.string.exp_never};

    /** octet-stream: other MIME types make some providers append an extra extension (".asc.key"). */
    private static final String MIME_KEYS = "application/octet-stream";

    private FragmentKeyDetailsBinding binding;
    private KeyDetailsViewModel vm;
    private KeyringViewModel keyring;

    /** Asks where to save the public key. */
    private final ActivityResultLauncher<String> savePublic = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_KEYS), uri -> {
                if (uri != null) vm.savePublic(uri);
            });
    /** Asks where to save the private key backup. */
    private final ActivityResultLauncher<String> backupSecret = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_KEYS), uri -> {
                if (uri != null) vm.backupSecret(uri);
            });

    /** Creates the KeyDetailsFragment; fragments need a public no-argument constructor. */
    public KeyDetailsFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentKeyDetailsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = ViewModels.of(this, KeyDetailsViewModel.class);
        keyring = ViewModels.shared(this, KeyringViewModel.class);
        String fp = requireArguments().getString(KeysFragment.ARG_FINGERPRINT, "");
        vm.load(fp);

        vm.key().observe(getViewLifecycleOwner(), this::show);
        Snackbars.observe(this, vm.messages());
        vm.deleted().observe(getViewLifecycleOwner(), e -> {
            if (e.consume() == null) return;
            keyring.refresh();
            NavHostFragment.findNavController(this).popBackStack();
        });

        binding.showQr.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString(KeysFragment.ARG_FINGERPRINT, fp);
            NavHostFragment.findNavController(this).navigate(R.id.action_details_to_qr, args);
        });
        binding.copyPublic.setOnClickListener(v -> {
            if (vm.publicArmored() != null) ClipboardHelper.copy(this, "OpenPGP public key", vm.publicArmored(), false);
        });
        binding.sharePublic.setOnClickListener(v -> {
            if (vm.publicArmored() != null) {
                ShareHelper.shareText(this, getString(R.string.public_key_share_subject), vm.publicArmored());
            }
        });
        binding.savePublic.setOnClickListener(v -> savePublic.launch(fileBase() + "_public.asc"));
        binding.backupSecret.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.detail_backup_secret)
                .setMessage(R.string.detail_backup_warning)
                .setPositiveButton(R.string.ok, (d, w) -> backupSecret.launch(fileBase() + "_SECRET.asc"))
                .setNegativeButton(R.string.cancel, null)
                .show());
        binding.delete.setOnClickListener(v -> confirmDelete());
        binding.changeExpiration.setOnClickListener(v -> chooseExpiration());
        binding.changePassphrase.setOnClickListener(v -> ChangePassphraseDialogFragment.show(this));
        binding.revoke.setOnClickListener(v -> confirmRevoke());
        binding.biometric.setOnClickListener(v -> toggleBiometric());

        getChildFragmentManager().setFragmentResultListener(REQ_EXPIRATION, getViewLifecycleOwner(),
                (k, b) -> vm.changeExpiration(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(REQ_REVOKE, getViewLifecycleOwner(),
                (k, b) -> vm.revoke(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(ChangePassphraseDialogFragment.REQUEST_KEY,
                getViewLifecycleOwner(), (k, b) -> vm.changePassphrase(
                        b.getCharArray(ChangePassphraseDialogFragment.RESULT_CURRENT),
                        b.getCharArray(ChangePassphraseDialogFragment.RESULT_NEW)));
        getChildFragmentManager().setFragmentResultListener(REQ_BIOMETRIC, getViewLifecycleOwner(),
                (k, b) -> vm.verifyForBiometric(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        vm.biometricPassphrase().observe(getViewLifecycleOwner(), e -> {
            char[] pass = e.consume();
            if (pass != null) KeyUnlock.enable(this, fingerprint(), labelOfKey(), pass, () -> {
                showBiometric(vm.key().getValue());
                Snackbars.show(this, getString(R.string.biometric_enabled));
            });
        });
        vm.changed().observe(getViewLifecycleOwner(), e -> {
            if (e.consume() != null) keyring.refresh();
        });
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /**
     * @param k key to display
     */
    private void show(KeyInfo k) {
        binding.avatar.setText(KeyAdapter.initials(k));
        binding.name.setText(KeyAdapter.title(k, getString(R.string.no_user_id)));
        binding.email.setText(k.email);
        binding.email.setVisibility(k.name.isEmpty() || k.email.isEmpty() ? View.GONE : View.VISIBLE);
        int status = KeyAdapter.statusText(k);
        binding.status.setVisibility(status == 0 ? View.GONE : View.VISIBLE);
        if (status != 0) binding.status.setText(status);
        binding.fingerprint.setText(k.formattedFingerprint());
        binding.algorithm.setText(k.algorithm);
        binding.type.setText(k.hasSecret ? R.string.detail_type_pair : R.string.detail_type_public);
        binding.created.setText(Formats.date(requireContext(), k.created));
        binding.expires.setText(k.expires == null ? getString(R.string.detail_never)
                : Formats.date(requireContext(), k.expires));
        boolean multipleIds = k.userIds.size() > 1;
        binding.userIdsLabel.setVisibility(multipleIds ? View.VISIBLE : View.GONE);
        binding.userIds.setVisibility(multipleIds ? View.VISIBLE : View.GONE);
        binding.userIds.setText(String.join("\n", k.userIds));
        binding.backupSecret.setVisibility(k.hasSecret ? View.VISIBLE : View.GONE);
        // Editing needs the private key; a revoked key can't be brought back.
        int editable = k.hasSecret && !k.revoked ? View.VISIBLE : View.GONE;
        binding.changeExpiration.setVisibility(editable);
        binding.changePassphrase.setVisibility(k.hasSecret ? View.VISIBLE : View.GONE);
        binding.revoke.setVisibility(editable);
        showBiometric(k);
    }

    /**
     * Shows the biometric unlock switch for own keys if the device supports it (or if it is
     * already on, so it can be turned off).
     *
     * @param k the shown key, may be {@code null}
     */
    private void showBiometric(@Nullable KeyInfo k) {
        if (binding == null) return;
        boolean enabled = vm.biometricEnabled();
        boolean visible = k != null && k.hasSecret && (enabled || KeyUnlock.available(requireContext()));
        binding.biometricRow.setVisibility(visible ? View.VISIBLE : View.GONE);
        binding.biometric.setChecked(enabled);
    }

    /** Turns biometric unlock off, or starts turning it on by asking for the passphrase. */
    private void toggleBiometric() {
        // The switch only reflects the stored state; it flips once the change is done.
        binding.biometric.setChecked(vm.biometricEnabled());
        if (vm.biometricEnabled()) {
            vm.disableBiometric();
            showBiometric(vm.key().getValue());
        } else {
            PassphraseDialogFragment.show(this, REQ_BIOMETRIC, labelOfKey());
        }
    }

    /**
     * @return fingerprint of the shown key
     */
    private String fingerprint() {
        return requireArguments().getString(KeysFragment.ARG_FINGERPRINT, "");
    }

    /**
     * @return base for export file names, e.g. "Alice_Muster_539B6E9C"
     */
    private String fileBase() {
        KeyInfo k = vm.key().getValue();
        if (k == null) return "key";
        String base = KeyAdapter.title(k, "key");
        String id = k.keyId();
        return FileNames.sanitize(base) + "_" + id.substring(id.length() - 8).toUpperCase(Locale.ROOT);
    }

    /** Lets the user pick a new expiration (from today), then asks for the passphrase. */
    private void chooseExpiration() {
        String[] labels = new String[EXPIRATION_LABELS.length];
        for (int i = 0; i < labels.length; i++) labels[i] = getString(EXPIRATION_LABELS[i]);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.expiration_dialog_title)
                .setItems(labels, (d, which) -> {
                    int years = EXPIRATION_YEARS[which];
                    vm.pendingExpiration = years == 0 ? null : new Date(System.currentTimeMillis() + years * YEAR_MS);
                    KeyUnlock.ask(this, REQ_EXPIRATION, fingerprint(), labelOfKey());
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Explains revocation, lets the user pick a reason, then asks for the passphrase. */
    private void confirmRevoke() {
        DialogRevokeBinding b = DialogRevokeBinding.inflate(getLayoutInflater());
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.revoke_title)
                .setView(b.getRoot())
                .setPositiveButton(R.string.revoke_action, (d, w) -> {
                    int checked = b.reasons.getCheckedRadioButtonId();
                    vm.pendingRevocation = checked == R.id.reason_compromised ? RevocationReason.COMPROMISED
                            : checked == R.id.reason_superseded ? RevocationReason.SUPERSEDED
                            : RevocationReason.RETIRED;
                    KeyUnlock.ask(this, REQ_REVOKE, fingerprint(), labelOfKey());
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * @return label of the shown key for the passphrase dialog
     */
    private String labelOfKey() {
        KeyInfo k = vm.key().getValue();
        return k != null ? k.label() : "";
    }

    /** Asks before deleting; warns more strongly for key pairs. */
    private void confirmDelete() {
        KeyInfo k = vm.key().getValue();
        if (k == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_confirm_title)
                .setMessage(getString(k.hasSecret ? R.string.delete_confirm_secret : R.string.delete_confirm_public,
                        k.label()))
                .setPositiveButton(R.string.delete, (d, w) -> vm.delete())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
