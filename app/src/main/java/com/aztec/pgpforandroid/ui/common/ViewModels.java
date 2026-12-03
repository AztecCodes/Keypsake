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

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStoreOwner;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.di.AppContainer;
import com.aztec.pgpforandroid.ui.file.FileViewModel;
import com.aztec.pgpforandroid.ui.incoming.IncomingViewModel;
import com.aztec.pgpforandroid.ui.keys.CreateKeyViewModel;
import com.aztec.pgpforandroid.ui.keys.KeyDetailsViewModel;
import com.aztec.pgpforandroid.ui.qr.KeyQrViewModel;
import com.aztec.pgpforandroid.ui.sign.SignViewModel;
import com.aztec.pgpforandroid.ui.text.TextViewModel;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Creates ViewModels with their dependencies from the {@link AppContainer} (constructor
 * injection), so ViewModels don't reach into the Application themselves.
 */
public final class ViewModels {

    /** Constructors of all ViewModels that need dependencies. */
    private static final Map<Class<?>, Function<AppContainer, ViewModel>> CREATORS = new HashMap<>();

    static {
        CREATORS.put(KeyringViewModel.class, c -> new KeyringViewModel(c.keys, c.documents, c.executors));
        CREATORS.put(CreateKeyViewModel.class, c -> new CreateKeyViewModel(c.keyGenerator, c.keys, c.executors));
        CREATORS.put(KeyDetailsViewModel.class,
                c -> new KeyDetailsViewModel(c.keys, c.keyEditor, c.documents, c.vault, c.executors));
        CREATORS.put(IncomingViewModel.class, c -> new IncomingViewModel(c.documents, c.executors));
        CREATORS.put(KeyQrViewModel.class, c -> new KeyQrViewModel(c.keys, c.executors));
        CREATORS.put(TextViewModel.class, c -> new TextViewModel(c.pgp, c.keys, c.executors));
        CREATORS.put(FileViewModel.class, c -> new FileViewModel(c.pgp, c.keys, c.documents, c.executors));
        CREATORS.put(SignViewModel.class, c -> new SignViewModel(c.pgp, c.documents, c.executors));
    }

    /** Not instantiable. */
    private ViewModels() {
    }

    /**
     * ViewModel scoped to a fragment (cleared when the fragment is removed).
     *
     * @param fragment owner
     * @param type     ViewModel class
     * @param <T>      ViewModel type
     * @return the (possibly retained) instance
     */
    public static <T extends ViewModel> T of(Fragment fragment, Class<T> type) {
        return get(fragment, PgpApp.container(fragment.requireContext()), type);
    }

    /**
     * ViewModel scoped to the activity, shared by all screens.
     *
     * @param fragment any fragment of the activity
     * @param type     ViewModel class
     * @param <T>      ViewModel type
     * @return the shared instance
     */
    public static <T extends ViewModel> T shared(Fragment fragment, Class<T> type) {
        return get(fragment.requireActivity(), PgpApp.container(fragment.requireContext()), type);
    }

    /**
     * ViewModel scoped to an activity (for use in the activity itself).
     *
     * @param activity owner
     * @param type     ViewModel class
     * @param <T>      ViewModel type
     * @return the shared instance (same as {@link #shared} returns to its fragments)
     */
    public static <T extends ViewModel> T of(ComponentActivity activity, Class<T> type) {
        return get(activity, PgpApp.container(activity), type);
    }

    /**
     * @param owner     scope
     * @param container dependencies
     * @param type      ViewModel class
     * @param <T>       ViewModel type
     * @return the instance
     */
    private static <T extends ViewModel> T get(ViewModelStoreOwner owner, AppContainer container, Class<T> type) {
        return new ViewModelProvider(owner, new Factory(container)).get(type);
    }

    /** Factory that looks up the constructor in {@link #CREATORS}. */
    private static final class Factory implements ViewModelProvider.Factory {
        private final AppContainer container;

        /**
         * @param container dependencies
         */
        Factory(AppContainer container) {
            this.container = container;
        }

        /**
         * @param type ViewModel class
         * @param <T>  ViewModel type
         * @return a new instance with injected dependencies (or via its no-arg constructor)
         */
        @NonNull
        @Override
        public <T extends ViewModel> T create(@NonNull Class<T> type) {
            Function<AppContainer, ViewModel> creator = CREATORS.get(type);
            if (creator != null) return type.cast(creator.apply(container));
            try {
                return type.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalArgumentException("No factory for " + type, e);
            }
        }
    }
}
