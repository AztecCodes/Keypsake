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
package com.aztec.pgpforandroid;

import android.app.Application;
import android.content.Context;

import com.aztec.pgpforandroid.di.AppContainer;

/** Application entry point: builds the {@link AppContainer} and applies the saved theme. */
public class PgpApp extends Application {

    private AppContainer container;

    /** Creates the dependency container, applies the theme and removes stale temp files. */
    @Override
    public void onCreate() {
        super.onCreate();
        container = new AppContainer(this);
        container.settings.applyTheme();
        container.executors.background().execute(container.documents::clearTempFiles);
    }

    /**
     * @return the app's dependency container
     */
    public AppContainer container() {
        return container;
    }

    /**
     * @param context any context of this app
     * @return the dependency container
     */
    public static AppContainer container(Context context) {
        return ((PgpApp) context.getApplicationContext()).container();
    }
}
