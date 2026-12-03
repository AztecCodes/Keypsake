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
package com.aztec.pgpforandroid.ui.qr;

import android.content.Context;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatImageView;

/** ImageView whose height equals its width (capped so the QR code fits on landscape screens). */
public class SquareImageView extends AppCompatImageView {

    /**
     * Creates a new {@code SquareImageView}.
     *
     * @param context context
     */
    public SquareImageView(Context context) {
        super(context);
    }

    /**
     * Creates a new {@code SquareImageView}.
     *
     * @param context context
     * @param attrs   XML attributes
     */
    public SquareImageView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /**
     * Creates a new {@code SquareImageView}.
     *
     * @param context      context
     * @param attrs        XML attributes
     * @param defStyleAttr default style attribute
     */
    public SquareImageView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    /**
     * Makes the view square, at most 75 % of the screen height.
     *
     * @param widthMeasureSpec  width constraints
     * @param heightMeasureSpec height constraints
     */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int size = Math.min(getMeasuredWidth(), (int) (getResources().getDisplayMetrics().heightPixels * 0.75f));
        setMeasuredDimension(getMeasuredWidth(), size);
    }
}
