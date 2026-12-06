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
package com.aztec.pgpforandroid.domain.donation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A cryptocurrency that donations to the developer can be sent in, with the receiving address
 * and how payment request URIs are written for it. The addresses are checked against their
 * checksums by {@code DonationAddressesTest}, so a typo fails the build instead of losing money.
 */
public enum Coin {

    /** Bitcoin; payment requests follow BIP21 ({@code bitcoin:<address>?amount=<BTC>}). */
    BITCOIN("Bitcoin", "BTC", "bitcoin", "amount", "label", 8,
            "bc1qurc5c3a6f4z4qx022dt973kanvlsuhm0tdnl6g",
            "0.0001", "0.0002", "0.0005", "0.001"),

    /** Monero; payment requests use {@code monero:<address>?tx_amount=<XMR>}. */
    MONERO("Monero", "XMR", "monero", "tx_amount", "recipient_name", 12,
            "899oJQvhcugNFogWdBfTbfP8ZRXsiAMQACwbxc4E4drfXVemGU95SazJEyKumEJVfiMr42m2hfFbHEAdUaRQpi5D9UsFk5U",
            "0.05", "0.1", "0.25", "0.5");

    /** Name shown to the user, e.g. "Bitcoin". */
    public final String displayName;
    /** Currency code shown after amounts, e.g. "BTC". */
    public final String ticker;
    /** URI scheme of payment requests, e.g. "bitcoin". */
    public final String scheme;
    /** Query parameter for the amount. */
    public final String amountParameter;
    /** Query parameter for the recipient's name. */
    public final String labelParameter;
    /** Smallest unit as decimal places (satoshi: 8, piconero: 12). */
    public final int decimals;
    /** Receiving address. */
    public final String address;
    /** Suggested amounts in this currency. */
    public final List<BigDecimal> presets;

    /**
     * @param displayName     name shown to the user
     * @param ticker          currency code
     * @param scheme          URI scheme
     * @param amountParameter query parameter for the amount
     * @param labelParameter  query parameter for the recipient's name
     * @param decimals        decimal places of the smallest unit
     * @param address         receiving address
     * @param presets         suggested amounts
     */
    Coin(String displayName, String ticker, String scheme, String amountParameter, String labelParameter,
         int decimals, String address, String... presets) {
        this.displayName = displayName;
        this.ticker = ticker;
        this.scheme = scheme;
        this.amountParameter = amountParameter;
        this.labelParameter = labelParameter;
        this.decimals = decimals;
        this.address = address;
        List<BigDecimal> amounts = new ArrayList<>();
        for (String p : presets) amounts.add(new BigDecimal(p));
        this.presets = Collections.unmodifiableList(amounts);
    }
}
