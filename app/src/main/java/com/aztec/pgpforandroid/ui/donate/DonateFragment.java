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
package com.aztec.pgpforandroid.ui.donate;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.FragmentDonateBinding;
import com.aztec.pgpforandroid.domain.donation.Coin;
import com.aztec.pgpforandroid.domain.donation.PaymentRequest;
import com.aztec.pgpforandroid.ui.common.ClipboardHelper;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.aztec.pgpforandroid.ui.qr.QrRenderer;
import com.google.android.material.chip.Chip;
import com.google.zxing.WriterException;

import java.math.BigDecimal;

/**
 * Donations in Bitcoin or Monero: the user picks the currency and an amount, and the wallet app
 * opens with address and amount filled in (BIP21 / Monero payment URI). The payment is confirmed
 * in the wallet; Keypsake has no internet access and sends nothing itself. A QR code of the same
 * request serves wallets on other devices.
 */
public class DonateFragment extends Fragment {

    private FragmentDonateBinding binding;
    private DonateViewModel vm;
    private Chip[] presets;
    /** Content of the QR code currently shown, to render it only when it changes. */
    private String shownQr;

    /** Creates the DonateFragment; fragments need a public no-argument constructor. */
    public DonateFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentDonateBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = ViewModels.of(this, DonateViewModel.class);
        presets = new Chip[]{binding.preset1, binding.preset2, binding.preset3, binding.preset4};
        shownQr = null;

        binding.coin.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) vm.setCoin(id == R.id.coin_monero ? Coin.MONERO : Coin.BITCOIN);
        });
        for (int i = 0; i < presets.length; i++) {
            int index = i;
            presets[i].setOnClickListener(v -> {
                Coin coin = state().coin;
                binding.amount.setText(coin.presets.get(index).toPlainString());
                render(state()); // re-checks the chip if it was tapped while already selected
            });
        }
        binding.amount.addTextChangedListener(new AmountWatcher());
        binding.openWallet.setOnClickListener(v -> openWallet());
        binding.copyAddress.setOnClickListener(v -> {
            Coin coin = state().coin;
            ClipboardHelper.copy(this, coin.displayName, coin.address, false);
        });
        vm.state().observe(getViewLifecycleOwner(), this::render);
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /**
     * @return the ViewModel's current state
     */
    private DonateViewModel.State state() {
        return vm.state().getValue();
    }

    /**
     * Shows the state: currency, suggested amounts, amount field, QR code and address.
     *
     * @param s state to show
     */
    private void render(DonateViewModel.State s) {
        int coinButton = s.coin == Coin.MONERO ? R.id.coin_monero : R.id.coin_bitcoin;
        if (binding.coin.getCheckedButtonId() != coinButton) binding.coin.check(coinButton);

        BigDecimal amount = s.request != null ? s.request.amount : null;
        for (int i = 0; i < presets.length; i++) {
            BigDecimal preset = s.coin.presets.get(i);
            presets[i].setText(getString(R.string.donate_amount_with_unit, preset.toPlainString(), s.coin.ticker));
            presets[i].setChecked(amount != null && amount.compareTo(preset) == 0);
        }

        binding.amountLayout.setSuffixText(s.coin.ticker);
        if (!s.amountText.equals(String.valueOf(binding.amount.getText()))) binding.amount.setText(s.amountText);
        binding.amountLayout.setError(s.request == null
                ? getResources().getQuantityString(R.plurals.donate_amount_invalid, s.coin.decimals, s.coin.decimals)
                : null);
        binding.openWallet.setEnabled(s.request != null);

        // While the amount is invalid the code shows the address alone.
        String qr = (s.request != null ? s.request : new PaymentRequest(s.coin, null)).uri();
        if (!qr.equals(shownQr)) showQr(qr);
        binding.address.setText(s.coin.address);
    }

    /**
     * Renders a QR code with sharp (unfiltered) scaling.
     *
     * @param content payment URI
     */
    private void showQr(String content) {
        try {
            BitmapDrawable d = new BitmapDrawable(getResources(), QrRenderer.render(content));
            d.setFilterBitmap(false);
            binding.qr.setImageDrawable(d);
            shownQr = content;
        } catch (WriterException e) {
            binding.qr.setImageDrawable(null); // can't happen: payment URIs are short
            shownQr = null;
        }
    }

    /**
     * Opens the wallet app with the payment request. Without a wallet app the address is
     * copied instead.
     */
    private void openWallet() {
        DonateViewModel.State s = state();
        if (s.request == null) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(s.request.uri())));
        } catch (ActivityNotFoundException e) {
            PgpApp.container(requireContext()).clipboard.copy(s.coin.displayName, s.coin.address, false);
            Snackbars.show(this, getString(R.string.donate_no_wallet, s.coin.displayName));
        }
    }

    /** Passes edits of the amount field to the ViewModel. */
    private final class AmountWatcher implements TextWatcher {

        /** {@inheritDoc} */
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        /** {@inheritDoc} */
        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        /** {@inheritDoc} */
        @Override
        public void afterTextChanged(Editable s) {
            vm.setAmount(s.toString());
        }
    }
}
