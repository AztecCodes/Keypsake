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
import androidx.lifecycle.ViewModelProvider;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.FragmentKeyQrBinding;
import com.aztec.pgpforandroid.ui.common.UiUtils;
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

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (frames == null || binding == null || vm.paused) return;
            vm.current = (vm.current + 1) % frames.bitmaps.size();
            showFrame();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentKeyQrBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(KeyQrViewModel.class);
        vm.load(requireArguments().getString(KeysFragment.ARG_FINGERPRINT, ""));
        vm.frames().observe(getViewLifecycleOwner(), f -> {
            frames = f;
            binding.progress.setVisibility(View.GONE);
            binding.name.setText(f.key.label());
            binding.fingerprint.setText(f.key.formattedFingerprint());
            int n = f.bitmaps.size();
            boolean multi = n > 1;
            binding.hint.setText(multi ? getResources().getQuantityString(R.plurals.qr_hint_multi, n, n) : getString(R.string.qr_hint_single));
            binding.part.setVisibility(multi ? View.VISIBLE : View.GONE);
            binding.frameProgress.setVisibility(multi ? View.VISIBLE : View.GONE);
            binding.pause.setVisibility(multi ? View.VISIBLE : View.GONE);
            binding.frameProgress.setMax(n);
            if (vm.current >= n) vm.current = 0;
            showFrame();
            restartAnimation();
        });
        vm.messages().observe(getViewLifecycleOwner(), e -> {
            String msg = e.consume();
            if (msg != null) UiUtils.snackbar(this, msg);
        });
        binding.pause.setOnClickListener(v -> {
            vm.paused = !vm.paused;
            binding.pause.setText(vm.paused ? R.string.qr_resume : R.string.qr_pause);
            restartAnimation();
        });
        binding.pause.setText(vm.paused ? R.string.qr_resume : R.string.qr_pause);
    }

    @Override
    public void onResume() {
        super.onResume();
        // Full brightness makes codes much easier to scan from a screen.
        Window w = requireActivity().getWindow();
        WindowManager.LayoutParams lp = w.getAttributes();
        previousBrightness = lp.screenBrightness;
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        w.setAttributes(lp);
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        restartAnimation();
    }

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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        handler.removeCallbacks(tick);
        binding = null;
    }

    private void restartAnimation() {
        handler.removeCallbacks(tick);
        if (frames != null && frames.bitmaps.size() > 1 && !vm.paused && isResumed()) {
            handler.postDelayed(tick, FRAME_MS);
        }
    }

    private void showFrame() {
        BitmapDrawable d = new BitmapDrawable(getResources(), frames.bitmaps.get(vm.current));
        d.setFilterBitmap(false); // keep modules sharp when scaled up
        binding.qr.setImageDrawable(d);
        int n = frames.bitmaps.size();
        binding.part.setText(getString(R.string.qr_part, vm.current + 1, n));
        binding.frameProgress.setProgress(vm.current + 1);
    }
}
