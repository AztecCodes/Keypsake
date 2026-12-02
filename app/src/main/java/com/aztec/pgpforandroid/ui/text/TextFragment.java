package com.aztec.pgpforandroid.ui.text;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.databinding.FragmentTextBinding;
import com.aztec.pgpforandroid.ui.common.KeyDropdown;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.OutputCard;
import com.aztec.pgpforandroid.ui.common.PassphraseDialogFragment;
import com.aztec.pgpforandroid.ui.common.UiUtils;

import java.util.List;

/** Encrypt text for a recipient (optionally signed) and decrypt received messages. */
public class TextFragment extends Fragment {

    private static final String REQ_SIGN = "text_sign";
    private static final String REQ_DECRYPT = "text_decrypt";

    private FragmentTextBinding binding;
    private TextViewModel vm;
    private KeyringViewModel keyring;
    private KeyDropdown recipient;
    private KeyDropdown signer;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentTextBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(TextViewModel.class);
        keyring = new ViewModelProvider(requireActivity()).get(KeyringViewModel.class);

        recipient = new KeyDropdown(binding.recipientLayout, null, fp -> vm.recipient = fp);
        signer = new KeyDropdown(binding.signerLayout, getString(R.string.sign_with_none), fp -> vm.signer = fp);

        keyring.keys().observe(getViewLifecycleOwner(), keys -> {
            List<KeyInfo> enc = KeyringViewModel.encryptionKeys(keys);
            recipient.setKeys(enc, vm.recipient);
            vm.recipient = recipient.selected();
            binding.recipientLayout.setHelperText(enc.isEmpty() ? getString(R.string.no_encryption_keys) : null);
            List<KeyInfo> sign = KeyringViewModel.signingKeys(keys);
            signer.setKeys(sign, vm.signer);
            vm.signer = signer.selected();
            binding.signerLayout.setVisibility(sign.isEmpty() ? View.GONE : View.VISIBLE);
        });

        binding.paste.setOnClickListener(v -> {
            String clip = UiUtils.clipboardText(requireContext());
            if (clip == null || clip.isEmpty()) {
                UiUtils.snackbar(this, getString(R.string.clipboard_empty));
            } else {
                binding.input.setText(clip);
            }
        });
        binding.encrypt.setOnClickListener(v -> encrypt());
        binding.decrypt.setOnClickListener(v -> {
            String text = input();
            if (text.trim().isEmpty()) {
                binding.inputLayout.setError(getString(R.string.text_empty));
                return;
            }
            binding.inputLayout.setError(null);
            vm.prepareDecrypt(text);
        });

        getChildFragmentManager().setFragmentResultListener(REQ_SIGN, getViewLifecycleOwner(),
                (k, b) -> vm.encrypt(input(), b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(REQ_DECRYPT, getViewLifecycleOwner(),
                (k, b) -> vm.decrypt(input(), b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));

        vm.passphraseNeeded().observe(getViewLifecycleOwner(), e -> {
            KeyInfo key = e.consume();
            if (key != null) PassphraseDialogFragment.show(this, REQ_DECRYPT, key.label());
        });
        vm.output().observe(getViewLifecycleOwner(), out -> {
            OutputCard.bind(this, binding.output, out, vm::clearOutput);
            if (out != null) binding.scroll.post(() -> {
                if (binding != null) binding.scroll.smoothScrollTo(0, binding.output.getRoot().getTop());
            });
        });
        vm.busy().observe(getViewLifecycleOwner(), busy -> {
            binding.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            binding.encrypt.setEnabled(!busy);
            binding.decrypt.setEnabled(!busy);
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

    private void encrypt() {
        String text = input();
        if (text.isEmpty()) {
            binding.inputLayout.setError(getString(R.string.text_empty));
            return;
        }
        binding.inputLayout.setError(null);
        if (vm.recipient == null) {
            binding.recipientLayout.setError(getString(R.string.choose_recipient));
            return;
        }
        if (vm.signer != null) {
            PassphraseDialogFragment.show(this, REQ_SIGN, labelOf(vm.signer));
        } else {
            vm.encrypt(text, null);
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
