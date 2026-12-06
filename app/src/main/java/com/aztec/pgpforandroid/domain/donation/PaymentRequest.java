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
import java.util.regex.Pattern;

/**
 * A donation request: currency and optional amount, written as payment URI that wallet apps
 * open with address and amount filled in. Keypsake never sends anything itself; the user
 * confirms the payment in the wallet.
 */
public final class PaymentRequest {

    /** Recipient name passed to the wallet. */
    static final String RECIPIENT = "Keypsake";

    /** Digits with at most one decimal separator (after normalizing "," to "."). */
    private static final Pattern NUMBER = Pattern.compile("\\d*\\.?\\d*");

    /** Currency of the request. */
    public final Coin coin;
    /** Amount, or {@code null} to let the user enter it in the wallet. */
    public final BigDecimal amount;

    /**
     * Creates a payment request.
     *
     * @param coin   currency
     * @param amount positive amount with at most {@link Coin#decimals} decimal places, or
     *               {@code null} to let the user enter it in the wallet
     * @throws IllegalArgumentException if the amount is not valid for the currency
     */
    public PaymentRequest(Coin coin, BigDecimal amount) {
        if (amount != null && !isValid(coin, amount)) {
            throw new IllegalArgumentException("Invalid amount " + amount + " " + coin.ticker);
        }
        this.coin = coin;
        this.amount = amount == null ? null : amount.stripTrailingZeros();
    }

    /**
     * Parses an amount typed by the user. Accepts "." and "," as decimal separator and ignores
     * spaces.
     *
     * @param coin currency (limits the decimal places)
     * @param text user input
     * @return the amount, or {@code null} if the input is empty
     * @throws NumberFormatException if the input is not a positive amount with at most
     *                               {@link Coin#decimals} decimal places
     */
    public static BigDecimal parseAmount(Coin coin, String text) {
        String s = text.replaceAll("[\\s  ']", "").replace(',', '.');
        if (s.isEmpty()) return null;
        if (!NUMBER.matcher(s).matches() || s.equals(".")) throw new NumberFormatException(text);
        BigDecimal amount = new BigDecimal(s.startsWith(".") ? "0" + s : s);
        if (!isValid(coin, amount)) throw new NumberFormatException(text);
        return amount.stripTrailingZeros();
    }

    /**
     * @param coin   currency
     * @param amount amount
     * @return whether the amount is positive and has at most {@link Coin#decimals} decimal places
     */
    private static boolean isValid(Coin coin, BigDecimal amount) {
        return amount.signum() > 0 && amount.stripTrailingZeros().scale() <= coin.decimals;
    }

    /**
     * Writes the request as URI for wallet apps.
     *
     * @return the payment URI, e.g. {@code bitcoin:bc1q…?amount=0.0005&label=Keypsake}
     */
    public String uri() {
        StringBuilder uri = new StringBuilder(coin.scheme).append(':').append(coin.address).append('?');
        if (amount != null) uri.append(coin.amountParameter).append('=').append(amount.toPlainString()).append('&');
        return uri.append(coin.labelParameter).append('=').append(RECIPIENT).toString();
    }
}
