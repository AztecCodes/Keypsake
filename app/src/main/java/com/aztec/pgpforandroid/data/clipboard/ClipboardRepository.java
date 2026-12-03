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
package com.aztec.pgpforandroid.data.clipboard;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;

import com.aztec.pgpforandroid.data.settings.SettingsRepository;

/**
 * Clipboard access. Sensitive text (decrypted messages) is flagged so the system hides it in
 * clipboard previews, and is removed from the clipboard again after the delay chosen in the
 * settings.
 *
 * <p>Limits: the timer lives in the app process, so if Android kills the app before the delay
 * is over, the text stays (Android 13+ clears the clipboard itself after an hour). While the
 * app is in the foreground, the clipboard is only cleared if it still holds the copied text.
 * In the background Android doesn't let apps read the clipboard, so it is cleared without that
 * check; text copied in another app shortly before the delay ends can therefore be removed too.
 */
public final class ClipboardRepository {

    private final Context context;
    private final SettingsRepository settings;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clearTask = this::clearIfOurs;
    /** Sensitive text that is waiting to be cleared, {@code null} if none. */
    @Nullable
    private String pending;

    /**
     * Creates a new {@code ClipboardRepository}.
     *
     * @param context  any context
     * @param settings provides the auto-clear delay
     */
    public ClipboardRepository(Context context, SettingsRepository settings) {
        this.context = context.getApplicationContext();
        this.settings = settings;
    }

    /**
     * Copies text to the clipboard. Must be called on the main thread.
     *
     * @param label     clip label
     * @param text      text to copy
     * @param sensitive hide in clipboard previews and clear after the configured delay
     * @return seconds until the clipboard is cleared, 0 if it isn't
     */
    public int copy(String label, String text, boolean sensitive) {
        ClipboardManager cm = manager();
        if (cm == null) return 0;
        ClipData clip = ClipData.newPlainText(label, text);
        if (sensitive) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(Build.VERSION.SDK_INT >= 33
                    ? ClipDescription.EXTRA_IS_SENSITIVE : "android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(extras);
        }
        cm.setPrimaryClip(clip);

        handler.removeCallbacks(clearTask);
        pending = null;
        int seconds = sensitive ? settings.getClipboardClearSeconds() : 0;
        if (seconds > 0) {
            pending = text;
            handler.postDelayed(clearTask, seconds * 1000L);
        }
        return seconds;
    }

    /**
     * Reads text from the clipboard.
     *
     * @return the clipboard's text, or {@code null} if empty
     */
    @Nullable
    public String read() {
        ClipboardManager cm = manager();
        if (cm == null || !cm.hasPrimaryClip()) return null;
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return null;
        CharSequence text = clip.getItemAt(0).coerceToText(context);
        return text == null ? null : text.toString();
    }

    /**
     * Returns whether sensitive text is waiting to be cleared.
     *
     * @return {@code true} while a clear is scheduled
     */
    @VisibleForTesting
    public boolean isClearPending() {
        return pending != null;
    }

    /** Clears the clipboard if it still holds the sensitive text (or can't be read). */
    private void clearIfOurs() {
        String ours = pending;
        pending = null;
        ClipboardManager cm = manager();
        if (ours == null || cm == null) return;
        ClipData current = cm.getPrimaryClip(); // null in the background on Android 10+
        if (current != null) {
            CharSequence now = current.getItemCount() > 0 ? current.getItemAt(0).getText() : null;
            if (now == null || !ours.contentEquals(now)) return; // the user copied something else
        }
        if (Build.VERSION.SDK_INT >= 28) {
            cm.clearPrimaryClip();
        } else {
            cm.setPrimaryClip(ClipData.newPlainText("", ""));
        }
    }

    /**
     * @return the system clipboard, {@code null} if unavailable
     */
    @Nullable
    private ClipboardManager manager() {
        return ContextCompat.getSystemService(context, ClipboardManager.class);
    }
}
