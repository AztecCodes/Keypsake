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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.math.BigDecimal;

/** Amount parsing and payment URIs (BIP21 for Bitcoin, monero: URIs for Monero). */
public class PaymentRequestTest {

    private static final String BTC = "bc1qurc5c3a6f4z4qx022dt973kanvlsuhm0tdnl6g";
    private static final String XMR =
            "899oJQvhcugNFogWdBfTbfP8ZRXsiAMQACwbxc4E4drfXVemGU95SazJEyKumEJVfiMr42m2hfFbHEAdUaRQpi5D9UsFk5U";

    private static void assertInvalid(Coin coin, String text) {
        try {
            PaymentRequest.parseAmount(coin, text);
            fail("accepted \"" + text + "\"");
        } catch (NumberFormatException expected) {
            // ok
        }
    }

    @Test
    public void parsesAmountsWithPointOrComma() {
        assertEquals(0, new BigDecimal("0.0005").compareTo(PaymentRequest.parseAmount(Coin.BITCOIN, "0.0005")));
        assertEquals(0, new BigDecimal("0.0005").compareTo(PaymentRequest.parseAmount(Coin.BITCOIN, "0,0005")));
        assertEquals(0, new BigDecimal("0.5").compareTo(PaymentRequest.parseAmount(Coin.MONERO, " .50 ")));
        assertEquals(0, new BigDecimal("1").compareTo(PaymentRequest.parseAmount(Coin.MONERO, "1.")));
        assertEquals(0, new BigDecimal("1000").compareTo(PaymentRequest.parseAmount(Coin.MONERO, "1'000")));
        assertNull(PaymentRequest.parseAmount(Coin.BITCOIN, ""));
        assertNull(PaymentRequest.parseAmount(Coin.BITCOIN, "  "));
    }

    @Test
    public void rejectsInvalidAmounts() {
        for (String text : new String[]{".", "0", "0.000", "-1", "1e3", "abc", "1.2.3", "1,2,3", "0x10"}) {
            assertInvalid(Coin.BITCOIN, text);
        }
        assertInvalid(Coin.BITCOIN, "0.000000001"); // smaller than a satoshi
        assertEquals(0, new BigDecimal("0.00000001").compareTo(PaymentRequest.parseAmount(Coin.BITCOIN, "0.00000001")));
        assertInvalid(Coin.MONERO, "0.0000000000001"); // smaller than a piconero
        assertEquals(0, new BigDecimal("1E-12").compareTo(PaymentRequest.parseAmount(Coin.MONERO, "0.000000000001")));
    }

    @Test
    public void bitcoinUriFollowsBip21() {
        assertEquals("bitcoin:" + BTC + "?amount=0.0005&label=Keypsake",
                new PaymentRequest(Coin.BITCOIN, new BigDecimal("0.00050")).uri());
        assertEquals("bitcoin:" + BTC + "?amount=100&label=Keypsake",
                new PaymentRequest(Coin.BITCOIN, new BigDecimal("100.0")).uri());
        assertEquals("bitcoin:" + BTC + "?label=Keypsake", new PaymentRequest(Coin.BITCOIN, null).uri());
    }

    @Test
    public void moneroUriUsesTxAmount() {
        assertEquals("monero:" + XMR + "?tx_amount=0.1&recipient_name=Keypsake",
                new PaymentRequest(Coin.MONERO, new BigDecimal("0.10")).uri());
        assertEquals("monero:" + XMR + "?recipient_name=Keypsake", new PaymentRequest(Coin.MONERO, null).uri());
    }

    @Test
    public void presetsAreValidAmounts() {
        for (Coin coin : Coin.values()) {
            assertEquals(4, coin.presets.size());
            for (BigDecimal preset : coin.presets) {
                assertEquals(0, preset.compareTo(PaymentRequest.parseAmount(coin, preset.toPlainString())));
            }
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void constructorRejectsInvalidAmount() {
        new PaymentRequest(Coin.BITCOIN, BigDecimal.ZERO);
    }
}
