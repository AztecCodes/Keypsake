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

import androidx.annotation.StringRes;

/**
 * Text produced by a ViewModel without access to a {@link Context}: either a string resource
 * with arguments (resolved in the current language when shown) or a literal string.
 */
public final class UiText {

    @StringRes
    private final int resId;
    private final Object[] args;
    private final String literal;

    /**
     * @param resId   string resource, 0 for literal text
     * @param args    format arguments
     * @param literal literal text if {@code resId} is 0
     */
    private UiText(int resId, Object[] args, String literal) {
        this.resId = resId;
        this.args = args;
        this.literal = literal;
    }

    /**
     * Creates a text from a string resource.
     *
     * @param resId string resource
     * @param args  format arguments
     * @return text from a resource
     */
    public static UiText of(@StringRes int resId, Object... args) {
        return new UiText(resId, args, null);
    }

    /**
     * Creates a text that is shown as-is.
     *
     * @param text literal text (not translated)
     * @return text as-is
     */
    public static UiText literal(String text) {
        return new UiText(0, new Object[0], text);
    }

    /**
     * Resolves the text in the context's current language.
     *
     * @param context context with the current configuration (language)
     * @return the displayable string
     */
    public String resolve(Context context) {
        return resId == 0 ? literal : context.getString(resId, args);
    }
}
