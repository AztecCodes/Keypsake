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
package com.aztec.pgpforandroid.di;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Threads used by the app: a small pool for blocking crypto/IO work and the main thread. */
public final class AppExecutors {

    private final Executor background;
    private final Executor mainThread;

    /** Creates the default executors (2 background threads + main looper). */
    public AppExecutors() {
        this(Executors.newFixedThreadPool(2), new MainThreadExecutor());
    }

    /**
     * Creates a new {@code AppExecutors}.
     *
     * @param background executor for blocking work
     * @param mainThread executor that runs on the UI thread
     */
    public AppExecutors(Executor background, Executor mainThread) {
        this.background = background;
        this.mainThread = mainThread;
    }

    /**
     * Returns the executor for blocking work (crypto, disk, network).
     *
     * @return executor for blocking work (crypto, disk, network)
     */
    public Executor background() {
        return background;
    }

    /**
     * Returns the executor that runs tasks on the UI thread.
     *
     * @return executor that runs tasks on the UI thread
     */
    public Executor mainThread() {
        return mainThread;
    }

    /**
     * Stops the background pool (only needed in tests).
     */
    public void shutdown() {
        if (background instanceof ExecutorService) ((ExecutorService) background).shutdown();
    }

    /** Posts tasks to the main looper. */
    private static final class MainThreadExecutor implements Executor {
        private final Handler handler = new Handler(Looper.getMainLooper());

        /**
         * @param command task to run on the UI thread
         */
        @Override
        public void execute(Runnable command) {
            handler.post(command);
        }
    }
}
