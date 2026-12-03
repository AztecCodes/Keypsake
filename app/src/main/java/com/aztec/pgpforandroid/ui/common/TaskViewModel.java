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

import androidx.annotation.StringRes;
import androidx.core.util.Consumer;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.aztec.pgpforandroid.di.AppExecutors;

import java.util.concurrent.Callable;

/**
 * Base ViewModel that runs blocking work on a background thread (never on the UI thread),
 * publishes a "busy" state and one-shot user messages, and keeps results across rotation.
 */
public abstract class TaskViewModel extends ViewModel {

    private final AppExecutors executors;
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<UiText>> messages = new MutableLiveData<>();
    /** Number of running tasks; only touched on the main thread. */
    private int running;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param executors threads to use
     */
    protected TaskViewModel(AppExecutors executors) {
        this.executors = executors;
    }

    /**
     * Returns {@code true} while at least one task runs.
     *
     * @return {@code true} while at least one task runs
     */
    public LiveData<Boolean> busy() {
        return busy;
    }

    /**
     * Returns one-shot messages for the user (shown as snackbars).
     *
     * @return one-shot messages for the user (shown as snackbars)
     */
    public LiveData<Event<UiText>> messages() {
        return messages;
    }

    /**
     * Publishes a message. Must be called on the main thread.
     *
     * @param text the message
     */
    protected void message(UiText text) {
        messages.setValue(new Event<>(text));
    }

    /**
     * Publishes a message from a string resource. Must be called on the main thread.
     *
     * @param resId string resource
     * @param args  format arguments
     */
    protected void message(@StringRes int resId, Object... args) {
        message(UiText.of(resId, args));
    }

    /**
     * Runs work in the background; failures are shown as messages.
     *
     * @param work      blocking work
     * @param onSuccess runs on the main thread with the result
     * @param <T>       result type
     */
    protected <T> void launch(Callable<T> work, Consumer<T> onSuccess) {
        launch(work, onSuccess, null);
    }

    /**
     * Runs work in the background.
     *
     * @param work      blocking work
     * @param onSuccess runs on the main thread with the result, may be {@code null}
     * @param onError   runs on the main thread on failure; {@code null} shows the error as message
     * @param <T>       result type
     */
    protected <T> void launch(Callable<T> work, Consumer<T> onSuccess, Consumer<Exception> onError) {
        running++;
        busy.setValue(true);
        executors.background().execute(() -> {
            try {
                T result = work.call();
                executors.mainThread().execute(() -> {
                    done();
                    if (onSuccess != null) onSuccess.accept(result);
                });
            } catch (Exception e) {
                executors.mainThread().execute(() -> {
                    done();
                    if (onError != null) onError.accept(e);
                    else message(ErrorTexts.of(e));
                });
            }
        });
    }

    /** Marks one task as finished and updates {@link #busy()}. */
    private void done() {
        running = Math.max(0, running - 1);
        busy.setValue(running > 0);
    }
}
