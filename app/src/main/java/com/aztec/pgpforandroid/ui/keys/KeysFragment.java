package com.aztec.pgpforandroid.ui.keys;

import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.net.Uri;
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
import com.aztec.pgpforandroid.databinding.DialogPasteKeyBinding;
import com.aztec.pgpforandroid.databinding.FragmentKeysBinding;
import com.aztec.pgpforandroid.databinding.SheetAddKeyBinding;
import com.aztec.pgpforandroid.ui.common.KeyringViewModel;
import com.aztec.pgpforandroid.ui.common.UiUtils;
import com.aztec.pgpforandroid.ui.qr.ScanFragment;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.nio.charset.StandardCharsets;

/** List of all keys plus the entry points for generating and importing keys. */
public class KeysFragment extends Fragment {

    public static final String ARG_FINGERPRINT = "fingerprint";

    private FragmentKeysBinding binding;
    private KeyringViewModel keyring;
    private KeyAdapter adapter;

    private final ActivityResultLauncher<String[]> openKeyFile =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importFile);

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        keyring = new ViewModelProvider(requireActivity()).get(KeyringViewModel.class);
        // Result of the QR scanner screen.
        getParentFragmentManager().setFragmentResultListener(ScanFragment.REQUEST_KEY, this, (key, result) -> {
            byte[] data = result.getByteArray(ScanFragment.RESULT_DATA);
            if (data != null) keyring.importBytes(data);
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentKeysBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new KeyAdapter(k -> openDetails(k.fingerprint));
        binding.list.setAdapter(adapter);
        binding.fab.setOnClickListener(v -> showAddSheet());
        binding.list.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull androidx.recyclerview.widget.RecyclerView rv, int dx, int dy) {
                if (dy > 8) binding.fab.shrink();
                else if (dy < -8) binding.fab.extend();
            }
        });

        keyring.keys().observe(getViewLifecycleOwner(), keys -> {
            adapter.submitList(keys);
            binding.empty.setVisibility(keys.isEmpty() ? View.VISIBLE : View.GONE);
        });
        keyring.busy().observe(getViewLifecycleOwner(),
                busy -> binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE));
        keyring.messages().observe(getViewLifecycleOwner(), e -> {
            String msg = e.consume();
            if (msg != null) UiUtils.snackbar(this, msg);
        });
        keyring.imported().observe(getViewLifecycleOwner(), e -> {
            String fp = e.consume();
            if (fp != null) openDetails(fp);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        keyring.refresh(); // expiry state may have changed
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void openDetails(String fingerprint) {
        Bundle args = new Bundle();
        args.putString(ARG_FINGERPRINT, fingerprint);
        NavHostFragment.findNavController(this).navigate(R.id.action_keys_to_details, args);
    }

    private void showAddSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        SheetAddKeyBinding b = SheetAddKeyBinding.inflate(getLayoutInflater());
        sheet.setContentView(b.getRoot());
        b.rowGenerate.setOnClickListener(v -> {
            sheet.dismiss();
            NavHostFragment.findNavController(this).navigate(R.id.action_keys_to_create);
        });
        b.rowImportFile.setOnClickListener(v -> {
            sheet.dismiss();
            try {
                openKeyFile.launch(new String[]{"*/*"});
            } catch (ActivityNotFoundException e) {
                UiUtils.snackbar(this, getString(R.string.no_app_for_files));
            }
        });
        b.rowPaste.setOnClickListener(v -> {
            sheet.dismiss();
            showPasteDialog();
        });
        b.rowScan.setOnClickListener(v -> {
            sheet.dismiss();
            NavHostFragment.findNavController(this).navigate(R.id.action_keys_to_scan);
        });
        sheet.show();
    }

    private void showPasteDialog() {
        DialogPasteKeyBinding b = DialogPasteKeyBinding.inflate(getLayoutInflater());
        String clip = UiUtils.clipboardText(requireContext());
        if (clip != null && clip.contains("-----BEGIN PGP")) b.keyText.setText(clip);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.paste_key_title)
                .setView(b.getRoot())
                .setPositiveButton(R.string.import_action, (d, w) -> {
                    String text = b.keyText.getText() == null ? "" : b.keyText.getText().toString();
                    if (!text.trim().isEmpty()) keyring.importBytes(text.getBytes(StandardCharsets.UTF_8));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void importFile(Uri uri) {
        if (uri == null) return;
        ContentResolver resolver = requireContext().getContentResolver();
        keyring.importFrom(() -> resolver.openInputStream(uri));
    }
}
