package com.aztec.pgpforandroid.ui.sign;

import android.content.ActivityNotFoundException;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.databinding.FragmentSignBinding;
import com.aztec.pgpforandroid.ui.common.KeyDropdown;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.OutputCard;
import com.aztec.pgpforandroid.ui.common.PassphraseDialogFragment;
import com.aztec.pgpforandroid.ui.common.PickedFile;
import com.aztec.pgpforandroid.ui.common.UiUtils;

import java.util.List;

/** Clear-sign / verify text, and create / verify detached signatures for files. */
public class SignFragment extends Fragment {

    private static final String REQ_SIGN_TEXT = "sign_text";
    private static final String REQ_SIGN_FILE = "sign_file";

    private FragmentSignBinding binding;
    private SignViewModel vm;
    private KeyringViewModel keyring;
    private KeyDropdown signer;

    private final ActivityResultLauncher<String[]> pickData = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) vm.setDataFile(new PickedFile(requireContext(), uri));
            });
    private final ActivityResultLauncher<String[]> pickSignature = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) vm.setSignatureFile(new PickedFile(requireContext(), uri));
            });
    private final ActivityResultLauncher<String> createSignature = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/octet-stream"), uri -> {
                if (uri != null) vm.signFile(requireContext().getContentResolver(), uri);
                else vm.cancelPending();
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSignBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(SignViewModel.class);
        keyring = new ViewModelProvider(requireActivity()).get(KeyringViewModel.class);

        signer = new KeyDropdown(binding.signerLayout, null, fp -> vm.signer = fp);
        keyring.keys().observe(getViewLifecycleOwner(), keys -> {
            List<KeyInfo> sign = KeyringViewModel.signingKeys(keys);
            signer.setKeys(sign, vm.signer);
            vm.signer = signer.selected();
            binding.signerLayout.setHelperText(sign.isEmpty() ? getString(R.string.no_signing_keys) : null);
        });

        binding.mode.check(vm.fileMode ? R.id.mode_file : R.id.mode_text);
        binding.mode.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            vm.fileMode = id == R.id.mode_file;
            updateMode();
        });
        updateMode();

        binding.sigFile.choose.setText(R.string.sign_choose_signature);
        binding.sigFile.icon.setImageResource(R.drawable.ic_verified);
        binding.dataFile.choose.setOnClickListener(v -> launch(pickData));
        binding.sigFile.choose.setOnClickListener(v -> launch(pickSignature));
        binding.paste.setOnClickListener(v -> {
            String clip = UiUtils.clipboardText(requireContext());
            if (clip == null || clip.isEmpty()) UiUtils.snackbar(this, getString(R.string.clipboard_empty));
            else binding.input.setText(clip);
        });
        binding.sign.setOnClickListener(v -> sign());
        binding.verify.setOnClickListener(v -> verify());

        getChildFragmentManager().setFragmentResultListener(REQ_SIGN_TEXT, getViewLifecycleOwner(),
                (k, b) -> vm.signText(input(), b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(REQ_SIGN_FILE, getViewLifecycleOwner(), (k, b) ->
                vm.requestFileSignature(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        vm.pickSignatureOutput().observe(getViewLifecycleOwner(), e -> {
            String name = e.consume();
            if (name != null) createSignature.launch(name);
        });

        vm.output().observe(getViewLifecycleOwner(), out -> {
            OutputCard.bind(this, binding.output, out, vm::clearOutput);
            if (out != null) binding.scroll.post(() -> {
                if (binding != null) binding.scroll.smoothScrollTo(0, binding.output.getRoot().getTop());
            });
        });
        vm.dataFile().observe(getViewLifecycleOwner(), f -> PickedFile.bind(binding.dataFile, f));
        vm.signatureFile().observe(getViewLifecycleOwner(), f -> {
            PickedFile.bind(binding.sigFile, f);
            if (f == null) binding.sigFile.fileName.setText(R.string.sign_no_signature);
        });
        vm.fileSignature().observe(getViewLifecycleOwner(), s -> UiUtils.bindSignature(binding.fileSignature, s));
        vm.busy().observe(getViewLifecycleOwner(), busy -> {
            binding.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            binding.sign.setEnabled(!busy);
            binding.verify.setEnabled(!busy);
        });
        vm.messages().observe(getViewLifecycleOwner(), e -> {
            String msg = e.consume();
            if (msg != null) UiUtils.snackbar(this, msg);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void updateMode() {
        binding.textSection.setVisibility(vm.fileMode ? View.GONE : View.VISIBLE);
        binding.fileSection.setVisibility(vm.fileMode ? View.VISIBLE : View.GONE);
        binding.output.getRoot().setVisibility(!vm.fileMode && vm.output().getValue() != null ? View.VISIBLE : View.GONE);
        binding.fileSignature.getRoot().setVisibility(
                vm.fileMode && vm.fileSignature().getValue() != null ? View.VISIBLE : View.GONE);
    }

    private void sign() {
        if (vm.signer == null) {
            binding.signerLayout.setError(getString(R.string.no_signing_keys));
            return;
        }
        if (vm.fileMode) {
            if (vm.dataFile().getValue() == null) {
                UiUtils.snackbar(this, getString(R.string.choose_file_first));
                return;
            }
            PassphraseDialogFragment.show(this, REQ_SIGN_FILE, labelOf(vm.signer));
        } else {
            if (input().trim().isEmpty()) {
                binding.inputLayout.setError(getString(R.string.text_empty));
                return;
            }
            binding.inputLayout.setError(null);
            PassphraseDialogFragment.show(this, REQ_SIGN_TEXT, labelOf(vm.signer));
        }
    }

    private void verify() {
        if (vm.fileMode) {
            if (vm.dataFile().getValue() == null || vm.signatureFile().getValue() == null) {
                UiUtils.snackbar(this, getString(R.string.choose_file_first));
                return;
            }
            vm.verifyFile(requireContext().getContentResolver());
        } else {
            if (input().trim().isEmpty()) {
                binding.inputLayout.setError(getString(R.string.text_empty));
                return;
            }
            binding.inputLayout.setError(null);
            vm.verifyText(input());
        }
    }

    private void launch(ActivityResultLauncher<String[]> launcher) {
        try {
            launcher.launch(new String[]{"*/*"});
        } catch (ActivityNotFoundException e) {
            UiUtils.snackbar(this, getString(R.string.no_app_for_files));
        }
    }

    private String labelOf(String fingerprint) {
        List<KeyInfo> keys = keyring.keys().getValue();
        if (keys != null) for (KeyInfo k : keys) if (k.fingerprint.equals(fingerprint)) return k.label();
        return fingerprint;
    }

    private String input() {
        return binding.input.getText() == null ? "" : binding.input.getText().toString();
    }
}
