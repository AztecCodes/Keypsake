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
package com.aztec.pgpforandroid.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.ViewSignatureStatusBinding;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.SignatureResult;

/** Shows a signature verification result in the shared status card. */
public final class SignatureStatusBinder {

    /** Not instantiable. */
    private SignatureStatusBinder() {
    }

    /**
     * Shows a signature status: icon, color and description.
     *
     * @param b binding of {@code view_signature_status.xml}
     * @param r result to show; {@code null} hides the card
     */
    public static void bind(ViewSignatureStatusBinding b, @Nullable SignatureResult r) {
        if (r == null) {
            b.getRoot().setVisibility(View.GONE);
            return;
        }
        Context c = b.getRoot().getContext();
        String signer = r.signer != null ? r.signer : (r.keyId != null ? r.keyId : "?");
        switch (r.status) {
            case VALID:
                if (r.signerKeyNotValid) {
                    apply(b, R.drawable.ic_error, R.color.md_warning_container, R.color.md_on_warning_container,
                            details(c, r, c.getString(R.string.sig_valid_warning, signer)));
                } else {
                    apply(b, R.drawable.ic_check_circle, R.color.md_success_container, R.color.md_on_success_container,
                            details(c, r, c.getString(R.string.sig_valid, signer)));
                }
                break;
            case INVALID:
                apply(b, R.drawable.ic_error, R.color.md_error_container, R.color.md_on_error_container,
                        details(c, r, c.getString(R.string.sig_invalid)));
                break;
            case UNKNOWN_KEY:
                apply(b, R.drawable.ic_help, R.color.md_warning_container, R.color.md_on_warning_container,
                        c.getString(R.string.sig_unknown, r.keyId != null ? r.keyId : "?"));
                break;
            default:
                apply(b, R.drawable.ic_help, R.color.md_surface_container_highest, R.color.md_on_surface_variant,
                        c.getString(R.string.sig_none));
                break;
        }
    }

    /**
     * Adds signature time and signer fingerprint to the headline.
     *
     * @param c        context
     * @param r        result
     * @param headline first line
     * @return full text
     */
    private static String details(Context c, SignatureResult r, String headline) {
        StringBuilder sb = new StringBuilder(headline);
        if (r.signedAt != null && r.status == SignatureResult.Status.VALID) {
            sb.append('\n').append(c.getString(R.string.sig_date, Formats.dateTime(c, r.signedAt)));
        }
        if (r.signerFingerprint != null) {
            sb.append('\n').append(KeyInfo.formatFingerprint(r.signerFingerprint));
        }
        return sb.toString();
    }

    /**
     * @param b    binding
     * @param icon status icon
     * @param bg   card color
     * @param fg   text and icon color
     * @param text status text
     */
    private static void apply(ViewSignatureStatusBinding b, @DrawableRes int icon, @ColorRes int bg,
                              @ColorRes int fg, String text) {
        Context c = b.getRoot().getContext();
        b.getRoot().setVisibility(View.VISIBLE);
        b.getRoot().setCardBackgroundColor(ContextCompat.getColor(c, bg));
        b.statusIcon.setImageResource(icon);
        ImageViewCompat.setImageTintList(b.statusIcon, ColorStateList.valueOf(ContextCompat.getColor(c, fg)));
        b.statusText.setTextColor(ContextCompat.getColor(c, fg));
        b.statusText.setText(text);
    }
}
