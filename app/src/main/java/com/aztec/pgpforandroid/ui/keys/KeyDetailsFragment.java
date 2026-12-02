package com.aztec.pgpforandroid.ui.keys;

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
import androidx.navigation.fragment.NavHostFragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.databinding.FragmentKeyDetailsBinding;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.UiUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

/** Shows a key and lets the user share, export, back up or delete it. */
public class KeyDetailsFragment extends Fragment {

    // octet-stream: other MIME types make some providers append an extra extension (".asc.key").
    private static final String MIME_KEYS = "application/octet-stream";

    private FragmentKeyDetailsBinding binding;
    private KeyDetailsViewModel vm;
    private KeyringViewModel keyring;

    private final ActivityResultLauncher<String> savePublic = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_KEYS),
            uri -> {
                if (uri != null) vm.savePublic(requireContext().getContentResolver(), uri);
            });
    private final ActivityResultLauncher<String> backupSecret = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(MIME_KEYS),
            uri -> {
                if (uri != null) vm.backupSecret(requireContext().getContentResolver(), uri);
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentKeyDetailsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(KeyDetailsViewModel.class);
        keyring = new ViewModelProvider(requireActivity()).get(KeyringViewModel.class);
        String fp = requireArguments().getString(KeysFragment.ARG_FINGERPRINT, "");
        vm.load(fp);

        vm.key().observe(getViewLifecycleOwner(), this::show);
        vm.messages().observe(getViewLifecycleOwner(), e -> {
            String msg = e.consume();
            if (msg != null) UiUtils.snackbar(this, msg);
        });
        vm.deleted().observe(getViewLifecycleOwner(), e -> {
            if (e.consume() == null) return;
            keyring.refresh();
            NavHostFragment.findNavController(this).popBackStack();
        });

        binding.showQr.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString(KeysFragment.ARG_FINGERPRINT, fp);
            NavHostFragment.findNavController(this).navigate(R.id.action_details_to_qr, args);
        });
        binding.copyPublic.setOnClickListener(v -> {
            if (vm.publicArmored != null) UiUtils.copy(this, "OpenPGP public key", vm.publicArmored, false);
        });
        binding.sharePublic.setOnClickListener(v -> {
            if (vm.publicArmored != null) {
                UiUtils.shareText(this, getString(R.string.public_key_share_subject), vm.publicArmored);
            }
        });
        binding.savePublic.setOnClickListener(v -> savePublic.launch(fileBase() + "_public.asc"));
        binding.backupSecret.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.detail_backup_secret)
                .setMessage(R.string.detail_backup_warning)
                .setPositiveButton(R.string.ok, (d, w) -> backupSecret.launch(fileBase() + "_SECRET.asc"))
                .setNegativeButton(R.string.cancel, null)
                .show());
        binding.delete.setOnClickListener(v -> confirmDelete());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void show(KeyInfo k) {
        String title = !k.name.isEmpty() ? k.name : k.email;
        binding.avatar.setText(KeyAdapter.initials(k));
        binding.name.setText(title.isEmpty() ? getString(R.string.no_user_id) : title);
        binding.email.setText(k.email);
        binding.email.setVisibility(k.name.isEmpty() || k.email.isEmpty() ? View.GONE : View.VISIBLE);
        if (k.revoked || k.expired) {
            binding.status.setVisibility(View.VISIBLE);
            binding.status.setText(k.revoked ? R.string.badge_revoked : R.string.badge_expired);
        } else {
            binding.status.setVisibility(View.GONE);
        }
        binding.fingerprint.setText(k.formattedFingerprint());
        binding.algorithm.setText(k.algorithm);
        binding.type.setText(k.hasSecret ? R.string.detail_type_pair : R.string.detail_type_public);
        binding.created.setText(UiUtils.date(requireContext(), k.created));
        binding.expires.setText(k.expires == null ? getString(R.string.detail_never)
                : UiUtils.date(requireContext(), k.expires));
        boolean multipleIds = k.userIds.size() > 1;
        binding.userIdsLabel.setVisibility(multipleIds ? View.VISIBLE : View.GONE);
        binding.userIds.setVisibility(multipleIds ? View.VISIBLE : View.GONE);
        binding.userIds.setText(String.join("\n", k.userIds));
        binding.backupSecret.setVisibility(k.hasSecret ? View.VISIBLE : View.GONE);
    }

    private String fileBase() {
        KeyInfo k = vm.key().getValue();
        if (k == null) return "key";
        String base = !k.name.isEmpty() ? k.name : (!k.email.isEmpty() ? k.email : "key");
        String id = k.keyId();
        return base.replaceAll("[^\\p{L}\\p{N}@._-]+", "_") + "_" + id.substring(id.length() - 8).toUpperCase(Locale.ROOT);
    }

    private void confirmDelete() {
        KeyInfo k = vm.key().getValue();
        if (k == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_confirm_title)
                .setMessage(getString(k.hasSecret ? R.string.delete_confirm_secret : R.string.delete_confirm_public,
                        k.label()))
                .setPositiveButton(R.string.delete, (d, w) -> vm.delete())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
