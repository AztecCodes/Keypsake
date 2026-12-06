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

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.aztec.pgpforandroid.domain.donation.Coin;
import com.aztec.pgpforandroid.domain.donation.PaymentRequest;

import java.math.BigDecimal;

/** State of the donate screen: chosen currency and the amount as typed. */
public class DonateViewModel extends ViewModel {

    /** What the screen shows. */
    public static final class State {
        /** Chosen currency. */
        public final Coin coin;
        /** The amount field's text. */
        public final String amountText;
        /** Payment request, or {@code null} while the typed amount is invalid. */
        @Nullable
        public final PaymentRequest request;

        /**
         * @param coin       chosen currency
         * @param amountText the amount field's text
         * @param request    payment request, or {@code null} if the amount is invalid
         */
        State(Coin coin, String amountText, @Nullable PaymentRequest request) {
            this.coin = coin;
            this.amountText = amountText;
            this.request = request;
        }
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private Coin coin = Coin.BITCOIN;
    private String amountText = "";

    /** Starts with Bitcoin and no amount. */
    public DonateViewModel() {
        update();
    }

    /**
     * The screen's state.
     *
     * @return the current state; never {@code null}
     */
    public LiveData<State> state() {
        return state;
    }

    /**
     * Switches the currency. The amount is cleared because it was in the other currency.
     *
     * @param coin new currency
     */
    public void setCoin(Coin coin) {
        if (coin == this.coin) return;
        this.coin = coin;
        this.amountText = "";
        update();
    }

    /**
     * Updates the amount.
     *
     * @param text the amount as typed by the user
     */
    public void setAmount(String text) {
        if (text.equals(amountText)) return;
        amountText = text;
        update();
    }

    /** Publishes the state for the current input. */
    private void update() {
        PaymentRequest request;
        try {
            BigDecimal amount = PaymentRequest.parseAmount(coin, amountText);
            request = new PaymentRequest(coin, amount);
        } catch (NumberFormatException e) {
            request = null;
        }
        state.setValue(new State(coin, amountText, request));
    }
}
