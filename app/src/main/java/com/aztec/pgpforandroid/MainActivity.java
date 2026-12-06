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

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.aztec.pgpforandroid.databinding.ActivityMainBinding;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.UiText;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.aztec.pgpforandroid.ui.incoming.IncomingRequest;
import com.aztec.pgpforandroid.ui.incoming.IncomingRoute;
import com.aztec.pgpforandroid.ui.incoming.IncomingViewModel;
import com.google.android.material.snackbar.Snackbar;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Single activity hosting all screens (Navigation component). Top-level screens are reached via
 * the bottom navigation; settings and donations via the toolbar menu. Also receives text and files from other
 * apps (share, "Open with", text selection menu) and routes them to the right screen.
 */
public class MainActivity extends AppCompatActivity {

    private static final Set<Integer> TOP_LEVEL = new HashSet<>(Arrays.asList(
            R.id.nav_keys, R.id.nav_text, R.id.nav_files, R.id.nav_sign));

    private ActivityMainBinding binding;
    private IncomingViewModel incoming;
    private NavController navController;
    private boolean topLevel = true;
    private boolean imeVisible;
    private Insets systemBars = Insets.NONE;
    private int imeBottom;

    /** {@inheritDoc} Sets up edge-to-edge layout, navigation and the toolbar menu. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host);
        navController = host.getNavController();
        NavigationUI.setupActionBarWithNavController(this, navController,
                new AppBarConfiguration.Builder(TOP_LEVEL).build());
        NavigationUI.setupWithNavController(binding.bottomNav, navController);
        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            topLevel = TOP_LEVEL.contains(destination.getId());
            updateChrome();
            invalidateOptionsMenu();
        });

        addMenuProvider(new SettingsMenu(), this);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> onInsets(v, insets));

        incoming = ViewModels.of(this, IncomingViewModel.class);
        incoming.navigation().observe(this, event -> {
            IncomingRoute route = event.consume();
            if (route != null) navigateTo(route);
        });
        incoming.messages().observe(this, event -> {
            UiText text = event.consume();
            if (text != null) Snackbar.make(binding.navHost, text.resolve(this), Snackbar.LENGTH_LONG).show();
        });
        if (savedInstanceState == null) handleIntent(getIntent());
    }

    /**
     * Handles content shared with the app while it is already running.
     *
     * @param intent the new intent
     */
    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    /**
     * Passes text or files from other apps ("Share", "Open with", text selection) on for routing.
     *
     * @param intent the intent that started the activity
     */
    private void handleIntent(Intent intent) {
        IncomingRequest request = IncomingRequest.parse(intent);
        if (request != null) incoming.handle(request);
    }

    /**
     * Opens the screen for incoming content; key imports are started right away.
     *
     * @param route where the content goes
     */
    private void navigateTo(IncomingRoute route) {
        binding.bottomNav.setSelectedItemId(route.action.destination);
        if (route.action != IncomingRoute.Action.IMPORT_KEY) return;
        KeyringViewModel keyring = ViewModels.of(this, KeyringViewModel.class);
        if (route.uri != null) {
            keyring.importDocument(route.uri);
        } else if (route.text != null) {
            keyring.importBytes(route.text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Edge-to-edge: the app bar pads the status bar, the bottom navigation pads the navigation
     * bar. When the bottom navigation is hidden (detail screens, keyboard open) the content area
     * takes over the bottom inset.
     *
     * @param root   root view
     * @param insets window insets
     * @return insets for the children (horizontal insets consumed here)
     */
    private WindowInsetsCompat onInsets(View root, WindowInsetsCompat insets) {
        systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
        imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        root.setPadding(systemBars.left, 0, systemBars.right, 0);
        updateChrome();
        return new WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, systemBars.top, 0, systemBars.bottom))
                .build();
    }

    /** Shows the bottom navigation only on top-level screens without keyboard. */
    private void updateChrome() {
        boolean showNav = topLevel && !imeVisible;
        binding.bottomNav.setVisibility(showNav ? View.VISIBLE : View.GONE);
        int bottom = imeVisible ? imeBottom : (showNav ? 0 : systemBars.bottom);
        binding.navHost.setPadding(0, 0, 0, bottom);
    }

    /** {@inheritDoc} */
    @Override
    public boolean onSupportNavigateUp() {
        return navController.navigateUp() || super.onSupportNavigateUp();
    }

    /**
     * Toolbar overflow menu with the "Donate" and "Settings" entries (top-level screens only;
     * "Donate" not in builds without donations, see {@link BuildConfig#DONATIONS}).
     */
    private final class SettingsMenu implements MenuProvider {

        /** {@inheritDoc} */
        @Override
        public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
            inflater.inflate(R.menu.main, menu);
        }

        /** {@inheritDoc} */
        @Override
        public void onPrepareMenu(@NonNull Menu menu) {
            NavDestination current = navController.getCurrentDestination();
            boolean top = current == null || TOP_LEVEL.contains(current.getId());
            menu.findItem(R.id.action_settings).setVisible(top);
            menu.findItem(R.id.action_donate).setVisible(top && BuildConfig.DONATIONS);
        }

        /** {@inheritDoc} */
        @Override
        public boolean onMenuItemSelected(@NonNull MenuItem item) {
            if (item.getItemId() == R.id.action_settings) {
                navController.navigate(R.id.settings);
            } else if (item.getItemId() == R.id.action_donate) {
                navController.navigate(R.id.donate);
            } else {
                return false;
            }
            return true;
        }
    }
}
