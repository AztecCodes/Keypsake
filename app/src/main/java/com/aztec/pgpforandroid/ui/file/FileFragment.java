package com.aztec.pgpforandroid.ui.file;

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
import com.aztec.pgpforandroid.databinding.FragmentFileBinding;
import com.aztec.pgpforandroid.ui.common.KeyDropdown;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.PassphraseDialogFragment;
import com.aztec.pgpforandroid.ui.common.PickedFile;
import com.aztec.pgpforandroid.ui.common.UiUtils;

import java.util.List;

/** Encrypt files for a recipient and decrypt received files. */
public class FileFragment extends Fragment {

    private static final String REQ_SIGN = "file_sign";
    private static final String REQ_DECRYPT = "file_decrypt";
    private static final String MIME_ANY = "application/octet-stream";

    private FragmentFileBinding binding;
    private FileViewModel vm;
    private KeyringViewModel keyring;
    private KeyDropdown recipient;
    private KeyDropdown signer;

    private final ActivityResultLauncher<String[]> pickFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) vm.setFile(new PickedFile(requireContext(), uri));
            });
    private final ActivityResultLauncher<String> createEncrypted = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_ANY), uri -> {
                if (uri != null) vm.encrypt(requireContext().getContentResolver(), uri);
                else vm.cancelPendingSign();
            });
    private final ActivityResultLauncher<String> createDecrypted = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_ANY),
            uri -> vm.saveDecryptedTo(requireContext().getContentResolver(), uri));

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentFileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(FileViewModel.class);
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

        binding.armor.setChecked(vm.armor);
        binding.armor.setOnCheckedChangeListener((b, checked) -> vm.armor = checked);
        binding.file.choose.setOnClickListener(v -> {
            try {
                pickFile.launch(new String[]{"*/*"});
            } catch (ActivityNotFoundException e) {
                UiUtils.snackbar(this, getString(R.string.no_app_for_files));
            }
        });
        binding.encrypt.setOnClickListener(v -> encrypt());
        binding.decrypt.setOnClickListener(v -> {
            if (vm.file().getValue() == null) {
                UiUtils.snackbar(this, getString(R.string.choose_file_first));
                return;
            }
            vm.prepareDecrypt(requireContext().getContentResolver());
        });

        getChildFragmentManager().setFragmentResultListener(REQ_SIGN, getViewLifecycleOwner(), (k, b) ->
                vm.requestSignedEncrypt(b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));
        getChildFragmentManager().setFragmentResultListener(REQ_DECRYPT, getViewLifecycleOwner(), (k, b) ->
                vm.decrypt(requireContext().getContentResolver(),
                        b.getCharArray(PassphraseDialogFragment.RESULT_PASSPHRASE)));

        vm.file().observe(getViewLifecycleOwner(), f -> PickedFile.bind(binding.file, f));
        vm.passphraseNeeded().observe(getViewLifecycleOwner(), e -> {
            KeyInfo key = e.consume();
            if (key != null) PassphraseDialogFragment.show(this, REQ_DECRYPT, key.label());
        });
        vm.pickEncryptedOutput().observe(getViewLifecycleOwner(), e -> {
            String name = e.consume();
            if (name != null) createEncrypted.launch(name);
        });
        vm.saveDecrypted().observe(getViewLifecycleOwner(), e -> {
            String name = e.consume();
            if (name != null) createDecrypted.launch(name);
        });
        vm.resultText().observe(getViewLifecycleOwner(), t -> {
            binding.resultText.setVisibility(t == null ? View.GONE : View.VISIBLE);
            binding.resultText.setText(t);
        });
        vm.signature().observe(getViewLifecycleOwner(), s -> UiUtils.bindSignature(binding.signature, s));
        vm.busy().observe(getViewLifecycleOwner(), busy -> {
            binding.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
            binding.encrypt.setEnabled(!busy);
            binding.decrypt.setEnabled(!busy);
            binding.file.choose.setEnabled(!busy);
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
        if (vm.file().getValue() == null) {
            UiUtils.snackbar(this, getString(R.string.choose_file_first));
            return;
        }
        if (vm.recipient == null) {
            binding.recipientLayout.setError(getString(R.string.choose_recipient));
            return;
        }
        if (vm.signer != null) {
            PassphraseDialogFragment.show(this, REQ_SIGN, labelOf(vm.signer));
        } else {
            vm.requestEncrypt();
        }
    }

    private String labelOf(String fingerprint) {
        List<KeyInfo> keys = keyring.keys().getValue();
        if (keys != null) for (KeyInfo k : keys) if (k.fingerprint.equals(fingerprint)) return k.label();
        return fingerprint;
    }
}
