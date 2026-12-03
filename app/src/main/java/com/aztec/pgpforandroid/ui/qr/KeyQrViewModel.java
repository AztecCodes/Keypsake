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

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.qr.KeyQrCodec;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Renders the QR frames of a public key in the background and keeps the animation position. */
public class KeyQrViewModel extends TaskViewModel {

    /** Rendered frames plus the key they belong to. */
    public static final class Frames {
        /** The shown key. */
        public final KeyInfo key;
        /** One bitmap per frame (1 pixel per module). */
        public final List<Bitmap> bitmaps;

        /**
         * @param key     the key
         * @param bitmaps rendered frames
         */
        Frames(KeyInfo key, List<Bitmap> bitmaps) {
            this.key = key;
            this.bitmaps = Collections.unmodifiableList(bitmaps);
        }
    }

    private final KeyRepository keys;
    private final MutableLiveData<Frames> frames = new MutableLiveData<>();
    private String fingerprint;
    /** Index of the frame currently shown. */
    int current;
    /** Animation paused by the user. */
    boolean paused;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param keys      keyring
     * @param executors threads
     */
    public KeyQrViewModel(KeyRepository keys, AppExecutors executors) {
        super(executors);
        this.keys = keys;
    }

    /**
     * Returns the rendered frames.
     *
     * @return the rendered frames
     */
    public LiveData<Frames> frames() {
        return frames;
    }

    /**
     * Encodes and renders the key (only once per fingerprint).
     *
     * @param fp fingerprint of the key to show
     */
    void load(String fp) {
        if (fp.equals(fingerprint)) return;
        fingerprint = fp;
        launch(() -> {
            KeyInfo info = keys.info(fp);
            List<String> texts = KeyQrCodec.encode(keys.exportPublicMinimal(fp));
            List<Bitmap> bitmaps = new ArrayList<>(texts.size());
            for (String t : texts) bitmaps.add(QrRenderer.render(t));
            return new Frames(info, bitmaps);
        }, frames::setValue);
    }
}
