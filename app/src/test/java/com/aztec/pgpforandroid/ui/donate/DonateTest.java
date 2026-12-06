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

import static com.aztec.pgpforandroid.ui.TestUtil.idle;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.preference.Preference;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.MainActivity;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.domain.donation.Coin;
import com.aztec.pgpforandroid.ui.settings.SettingsFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

/** The donate screen opens the wallet app with a prefilled payment request. */
@RunWith(AndroidJUnit4.class)
public class DonateTest {

    private static Fragment current(MainActivity a) {
        NavHostFragment host = (NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host);
        return host.getChildFragmentManager().getPrimaryNavigationFragment();
    }

    private static String openWallet(View v) {
        Button open = v.findViewById(R.id.open_wallet);
        assertTrue(open.isEnabled());
        open.performClick();
        Application app = ApplicationProvider.getApplicationContext();
        Intent intent = shadowOf(app).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW, intent.getAction());
        return intent.getDataString();
    }

    @Test
    public void opensWalletWithAddressAndAmount() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                assertTrue(shadowOf(a).clickMenuItem(R.id.action_donate));
                idle();
                Fragment f = current(a);
                assertTrue(f instanceof DonateFragment);
                View v = f.requireView();
                EditText amount = v.findViewById(R.id.amount);
                TextInputLayout amountLayout = v.findViewById(R.id.amount_layout);

                // Bitcoin, amount left to the wallet.
                assertEquals(Coin.BITCOIN.address, ((TextView) v.findViewById(R.id.address)).getText().toString());
                assertNotNull(((ImageView) v.findViewById(R.id.qr)).getDrawable());
                assertEquals("bitcoin:" + Coin.BITCOIN.address + "?label=Keypsake", openWallet(v));

                // Suggested amount.
                Chip preset = v.findViewById(R.id.preset_3);
                assertEquals("0.0005 BTC", preset.getText().toString());
                preset.performClick();
                idle();
                assertEquals("0.0005", amount.getText().toString());
                assertTrue(preset.isChecked());
                assertEquals("bitcoin:" + Coin.BITCOIN.address + "?amount=0.0005&label=Keypsake", openWallet(v));

                // Own amount with decimal comma.
                amount.setText("0,00123");
                idle();
                assertFalse(preset.isChecked());
                assertEquals("bitcoin:" + Coin.BITCOIN.address + "?amount=0.00123&label=Keypsake", openWallet(v));

                // Smaller than a satoshi: rejected.
                amount.setText("0.000000001");
                idle();
                assertFalse(v.findViewById(R.id.open_wallet).isEnabled());
                assertNotNull(amountLayout.getError());

                // Monero clears the amount (other currency).
                v.findViewById(R.id.coin_monero).performClick();
                idle();
                assertEquals("", amount.getText().toString());
                assertNull(amountLayout.getError());
                assertEquals("XMR", amountLayout.getSuffixText().toString());
                assertEquals(Coin.MONERO.address, ((TextView) v.findViewById(R.id.address)).getText().toString());
                v.findViewById(R.id.preset_2).performClick();
                idle();
                assertEquals("monero:" + Coin.MONERO.address + "?tx_amount=0.1&recipient_name=Keypsake", openWallet(v));
            });
        }
    }

    @Test
    public void settingsLinkToDonateScreen() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                assertTrue(shadowOf(a).clickMenuItem(R.id.action_settings));
                idle();
                SettingsFragment settings = (SettingsFragment) current(a);
                Preference donate = settings.findPreference("donate");
                assertNotNull(donate);
                assertTrue(donate.isVisible());
                donate.performClick();
                idle();
                assertTrue(current(a) instanceof DonateFragment);
            });
        }
    }
}
