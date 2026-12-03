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

import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.FragmentKeyQrBinding;
import com.aztec.pgpforandroid.ui.common.Snackbars;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.aztec.pgpforandroid.ui.keys.KeysFragment;

/**
 * Shows a public key as QR code. Large keys (RSA) are shown as an animated sequence of codes
 * that {@link ScanFragment} collects; see {@link com.aztec.pgpforandroid.qr.KeyQrCodec}.
 */
public class KeyQrFragment extends Fragment {

    /** How long each frame of a multi-part code is shown. */
    private static final long FRAME_MS = 400;

    private FragmentKeyQrBinding binding;
    private KeyQrViewModel vm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private KeyQrViewModel.Frames frames;
    private float previousBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;

    /** Advances to the next frame and reschedules itself. */
    private final Runnable tick = new Runnable() {
        /** Shows the next frame. */
        @Override
        public void run() {
            if (frames == null || binding == null || vm.paused) return;
            vm.current = (vm.current + 1) % frames.bitmaps.size();
            showFrame();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    /** Creates the KeyQrFragment; fragments need a public no-argument constructor. */
    public KeyQrFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentKeyQrBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = ViewModels.of(this, KeyQrViewModel.class);
        vm.load(requireArguments().getString(KeysFragment.ARG_FINGERPRINT, ""));
        vm.frames().observe(getViewLifecycleOwner(), this::onFrames);
        Snackbars.observe(this, vm.messages());
        binding.pause.setOnClickListener(v -> {
            vm.paused = !vm.paused;
            binding.pause.setText(vm.paused ? R.string.qr_resume : R.string.qr_pause);
            restartAnimation();
        });
        binding.pause.setText(vm.paused ? R.string.qr_resume : R.string.qr_pause);
    }

    /**
     * @param f frames rendered by the ViewModel
     */
    private void onFrames(KeyQrViewModel.Frames f) {
        frames = f;
        int n = f.bitmaps.size();
        boolean multi = n > 1;
        binding.progress.setVisibility(View.GONE);
        binding.name.setText(f.key.label());
        binding.fingerprint.setText(f.key.formattedFingerprint());
        binding.hint.setText(multi ? getResources().getQuantityString(R.plurals.qr_hint_multi, n, n)
                : getString(R.string.qr_hint_single));
        binding.part.setVisibility(multi ? View.VISIBLE : View.GONE);
        binding.frameProgress.setVisibility(multi ? View.VISIBLE : View.GONE);
        binding.pause.setVisibility(multi ? View.VISIBLE : View.GONE);
        binding.frameProgress.setMax(n);
        if (vm.current >= n) vm.current = 0;
        showFrame();
        restartAnimation();
    }

    /** {@inheritDoc} Turns the screen brightness up, which makes codes much easier to scan. */
    @Override
    public void onResume() {
        super.onResume();
        Window w = requireActivity().getWindow();
        WindowManager.LayoutParams lp = w.getAttributes();
        previousBrightness = lp.screenBrightness;
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        w.setAttributes(lp);
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        restartAnimation();
    }

    /** {@inheritDoc} Restores brightness and stops the animation. */
    @Override
    public void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        Window w = requireActivity().getWindow();
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.screenBrightness = previousBrightness;
        w.setAttributes(lp);
        w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** {@inheritDoc} */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        handler.removeCallbacks(tick);
        binding = null;
    }

    /** (Re)starts the frame animation if there are several frames and it isn't paused. */
    private void restartAnimation() {
        handler.removeCallbacks(tick);
        if (frames != null && frames.bitmaps.size() > 1 && !vm.paused && isResumed()) {
            handler.postDelayed(tick, FRAME_MS);
        }
    }

    /** Displays the current frame with sharp (unfiltered) scaling. */
    private void showFrame() {
        BitmapDrawable d = new BitmapDrawable(getResources(), frames.bitmaps.get(vm.current));
        d.setFilterBitmap(false);
        binding.qr.setImageDrawable(d);
        binding.part.setText(getString(R.string.qr_part, vm.current + 1, frames.bitmaps.size()));
        binding.frameProgress.setProgress(vm.current + 1);
    }
}
