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

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Size;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.FragmentScanBinding;
import com.aztec.pgpforandroid.qr.KeyQrCodec;
import com.aztec.pgpforandroid.qr.QrCodeException;
import com.aztec.pgpforandroid.ui.common.ErrorTexts;
import com.aztec.pgpforandroid.ui.common.ViewModels;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Camera scanner for key QR codes, including animated multi-part codes. The scanned key is
 * returned to the previous screen via the Fragment Result API.
 */
public class ScanFragment extends Fragment {

    /** Fragment result key. */
    public static final String REQUEST_KEY = "scan_key";
    /** Result bundle key of the key data (byte[]). */
    public static final String RESULT_DATA = "data";

    private FragmentScanBinding binding;
    private ScanViewModel state;
    private ExecutorService analysisExecutor;
    private ProcessCameraProvider cameraProvider;

    /** Requests the camera permission. */
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) startCamera();
                else showPermissionNeeded();
            });

    /** Creates the ScanFragment; fragments need a public no-argument constructor. */
    public ScanFragment() {
    }

    /** {@inheritDoc} */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentScanBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    /** {@inheritDoc} Starts the camera or asks for permission. */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        state = ViewModels.of(this, ScanViewModel.class);
        analysisExecutor = Executors.newSingleThreadExecutor();
        binding.grant.setOnClickListener(v -> permission.launch(Manifest.permission.CAMERA));
        updateProgress();

        if (!requireContext().getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            binding.status.setText(R.string.scan_no_camera);
            return;
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permission.launch(Manifest.permission.CAMERA);
        }
    }

    /** {@inheritDoc} Releases the camera. */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (cameraProvider != null) cameraProvider.unbindAll();
        analysisExecutor.shutdown();
        binding = null;
    }

    /** Explains why the camera is needed and offers to ask again. */
    private void showPermissionNeeded() {
        binding.status.setText(R.string.scan_permission_needed);
        binding.grant.setVisibility(View.VISIBLE);
    }

    /** Binds preview and QR analysis to the view lifecycle. */
    private void startCamera() {
        binding.grant.setVisibility(View.GONE);
        binding.status.setText(R.string.scan_hint);
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(requireContext());
        future.addListener(() -> {
            if (binding == null) return;
            try {
                cameraProvider = future.get();
                bindUseCases(cameraProvider);
            } catch (Exception e) {
                binding.status.setText(R.string.scan_no_camera);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    /**
     * @param provider the camera provider
     */
    private void bindUseCases(ProcessCameraProvider provider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(binding.preview.getSurfaceProvider());
        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(new ResolutionSelector.Builder()
                        .setResolutionStrategy(new ResolutionStrategy(new Size(1600, 1200),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build())
                .build();
        analysis.setAnalyzer(analysisExecutor, new QrAnalyzer(text -> {
            View root = getView();
            if (root != null) root.post(() -> onScanned(text));
        }));
        CameraSelector selector;
        try {
            selector = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA;
        } catch (Exception e) {
            selector = CameraSelector.DEFAULT_BACK_CAMERA;
        }
        provider.unbindAll();
        provider.bindToLifecycle(getViewLifecycleOwner(), selector, preview, analysis);
    }

    /**
     * Feeds a decoded QR text to the assembler and returns the key once complete.
     *
     * @param text QR content
     */
    private void onScanned(String text) {
        if (binding == null || state.done) return;
        KeyQrCodec.Assembler.Result r;
        try {
            r = state.assembler.accept(text);
        } catch (QrCodeException e) {
            binding.status.setText(ErrorTexts.of(e).resolve(requireContext()));
            return;
        }
        if (r == KeyQrCodec.Assembler.Result.IGNORED) return;
        binding.getRoot().performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        updateProgress();
        if (r == KeyQrCodec.Assembler.Result.COMPLETE) {
            state.done = true;
            Bundle result = new Bundle();
            result.putByteArray(RESULT_DATA, state.assembler.payload());
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
            NavHostFragment.findNavController(this).popBackStack();
        }
    }

    /** Shows "Received x of n parts" for multi-part codes. */
    private void updateProgress() {
        int total = state.assembler.total();
        if (total <= 1) return;
        binding.progress.setVisibility(View.VISIBLE);
        binding.progress.setMax(total);
        binding.progress.setProgressCompat(state.assembler.received(), true);
        binding.status.setText(getResources().getQuantityString(R.plurals.scan_progress, total,
                state.assembler.received(), total));
    }
}
