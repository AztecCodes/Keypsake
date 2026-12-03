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

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.data.documents.DocumentRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.crypto.PgpDataType;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.nio.charset.StandardCharsets;

/**
 * Activity-scoped: decides what to do with content from other apps (by detecting the kind of
 * OpenPGP data) and hands it to the right screen.
 *
 * <p>The activity observes {@link #navigation()} to switch screens; the target screen observes
 * {@link #content()} and consumes the route if it is meant for it.
 */
public class IncomingViewModel extends TaskViewModel {

    /** Enough to detect the type of any OpenPGP data. */
    private static final int HEAD_BYTES = 8 * 1024;
    /** Cleartext signed files up to this size are verified as text. */
    private static final int MAX_TEXT_FILE = 1024 * 1024;

    private final DocumentRepository documents;
    private final MutableLiveData<Event<IncomingRoute>> navigation = new MutableLiveData<>();
    private final MutableLiveData<Event<IncomingRoute>> content = new MutableLiveData<>();
    private boolean returnResult;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param documents document access (to peek into shared files)
     * @param executors threads
     */
    public IncomingViewModel(DocumentRepository documents, AppExecutors executors) {
        super(executors);
        this.documents = documents;
    }

    /**
     * Returns routes the activity must navigate to.
     *
     * @return navigation events
     */
    public LiveData<Event<IncomingRoute>> navigation() {
        return navigation;
    }

    /**
     * Returns content for the screens; a screen consumes it only if the action is its own.
     *
     * @return content events
     */
    public LiveData<Event<IncomingRoute>> content() {
        return content;
    }

    /**
     * Tells whether the caller (editable text selection) expects the result back.
     *
     * @return {@code true} if a "Replace text" action should be offered
     */
    public boolean returnsResult() {
        return returnResult;
    }

    /**
     * Processes content from another app.
     *
     * @param request the parsed intent
     */
    public void handle(IncomingRequest request) {
        returnResult = request.returnResult;
        if (request.text != null) {
            route(forText(request.text, PgpDataType.detect(request.text)));
        } else if (request.uri != null) {
            Uri uri = request.uri;
            launch(() -> forFile(uri), this::route);
        }
    }

    /**
     * @param route where to go; published to the activity and the screens
     */
    private void route(IncomingRoute route) {
        navigation.setValue(new Event<>(route));
        content.setValue(new Event<>(route));
    }

    /**
     * Decides what to do with text.
     *
     * @param text the text
     * @param type its detected type
     * @return the route
     */
    static IncomingRoute forText(String text, PgpDataType type) {
        switch (type) {
            case PUBLIC_KEY:
            case SECRET_KEY:
                return new IncomingRoute(IncomingRoute.Action.IMPORT_KEY, text, null);
            case ENCRYPTED_MESSAGE:
                return new IncomingRoute(IncomingRoute.Action.DECRYPT_TEXT, text, null);
            case CLEARTEXT_SIGNED:
            case SIGNED_MESSAGE:
                return new IncomingRoute(IncomingRoute.Action.VERIFY_TEXT, text, null);
            default:
                return new IncomingRoute(IncomingRoute.Action.ENCRYPT_TEXT, text, null);
        }
    }

    /**
     * Decides what to do with a file by looking at its first bytes. Runs in the background.
     *
     * @param uri the file
     * @return the route
     * @throws Exception if the file can't be read
     */
    private IncomingRoute forFile(Uri uri) throws Exception {
        byte[] head = documents.readHead(uri, HEAD_BYTES);
        switch (PgpDataType.detect(head, head.length)) {
            case PUBLIC_KEY:
            case SECRET_KEY:
                return new IncomingRoute(IncomingRoute.Action.IMPORT_KEY, null, uri);
            case ENCRYPTED_MESSAGE:
                return new IncomingRoute(IncomingRoute.Action.DECRYPT_FILE, null, uri);
            case SIGNATURE:
                return new IncomingRoute(IncomingRoute.Action.VERIFY_SIGNATURE_FILE, null, uri);
            case CLEARTEXT_SIGNED:
                byte[] all = documents.readHead(uri, MAX_TEXT_FILE);
                return new IncomingRoute(IncomingRoute.Action.VERIFY_TEXT,
                        new String(all, StandardCharsets.UTF_8), null);
            default:
                return new IncomingRoute(IncomingRoute.Action.ENCRYPT_FILE, null, uri);
        }
    }
}
