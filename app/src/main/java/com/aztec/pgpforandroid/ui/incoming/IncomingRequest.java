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
package com.aztec.pgpforandroid.ui.incoming;

import android.content.Intent;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.core.content.IntentCompat;

/**
 * Content handed to the app by another app: shared text or files ("Share"), opened files
 * ("Open with") or selected text (text selection menu, {@link Intent#ACTION_PROCESS_TEXT}).
 */
public final class IncomingRequest {

    /** Shared or selected text, or {@code null}. */
    @Nullable
    public final String text;
    /** Shared or opened file, or {@code null}. */
    @Nullable
    public final Uri uri;
    /** The calling app wants the result back (editable text selection). */
    public final boolean returnResult;

    /**
     * @param text         text or {@code null}
     * @param uri          file or {@code null}
     * @param returnResult whether the result is sent back to the caller
     */
    IncomingRequest(@Nullable String text, @Nullable Uri uri, boolean returnResult) {
        this.text = text;
        this.uri = uri;
        this.returnResult = returnResult;
    }

    /**
     * Extracts the content of an intent that started the app.
     *
     * @param intent the intent, may be {@code null}
     * @return the request, or {@code null} if the intent carries nothing to process (normal launch)
     */
    @Nullable
    public static IncomingRequest parse(@Nullable Intent intent) {
        if (intent == null || intent.getAction() == null) return null;
        switch (intent.getAction()) {
            case Intent.ACTION_PROCESS_TEXT: {
                CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
                boolean readOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false);
                return text == null ? null : new IncomingRequest(text.toString(), null, !readOnly);
            }
            case Intent.ACTION_SEND: {
                Uri stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri.class);
                if (stream != null) return new IncomingRequest(null, stream, false);
                CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                return text == null ? null : new IncomingRequest(text.toString(), null, false);
            }
            case Intent.ACTION_VIEW:
                return intent.getData() == null ? null : new IncomingRequest(null, intent.getData(), false);
            default:
                return null;
        }
    }
}
