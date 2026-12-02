package com.aztec.pgpforandroid.ui.keys;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.util.Consumer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.databinding.ItemKeyBinding;

import java.util.Locale;

/** Key list rows. */
class KeyAdapter extends ListAdapter<KeyInfo, KeyAdapter.Holder> {

    private final Consumer<KeyInfo> onClick;

    KeyAdapter(Consumer<KeyInfo> onClick) {
        super(new DiffUtil.ItemCallback<KeyInfo>() {
            @Override
            public boolean areItemsTheSame(@NonNull KeyInfo a, @NonNull KeyInfo b) {
                return a.fingerprint.equals(b.fingerprint);
            }

            @Override
            public boolean areContentsTheSame(@NonNull KeyInfo a, @NonNull KeyInfo b) {
                return a.equals(b);
            }
        });
        this.onClick = onClick;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemKeyBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        KeyInfo k = getItem(position);
        ItemKeyBinding b = h.binding;
        String title = !k.name.isEmpty() ? k.name : (!k.email.isEmpty() ? k.email : b.getRoot().getContext().getString(R.string.no_user_id));
        b.name.setText(title);
        b.email.setText(k.name.isEmpty() ? "" : k.email);
        b.email.setVisibility(k.name.isEmpty() || k.email.isEmpty() ? View.GONE : View.VISIBLE);
        b.avatar.setText(initials(k));
        String id = k.keyId();
        b.keyId.setText(KeyInfo.formatFingerprint(id));
        b.badgeType.setText(k.hasSecret ? R.string.badge_key_pair : R.string.badge_public);
        b.badgeAlgorithm.setText(k.algorithm);
        if (k.revoked) {
            b.badgeStatus.setVisibility(View.VISIBLE);
            b.badgeStatus.setText(R.string.badge_revoked);
        } else if (k.expired) {
            b.badgeStatus.setVisibility(View.VISIBLE);
            b.badgeStatus.setText(R.string.badge_expired);
        } else {
            b.badgeStatus.setVisibility(View.GONE);
        }
        b.getRoot().setOnClickListener(v -> onClick.accept(k));
    }

    static String initials(KeyInfo k) {
        String src = !k.name.isEmpty() ? k.name : k.email;
        if (src.isEmpty()) return "?";
        String[] parts = src.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        sb.appendCodePoint(parts[0].codePointAt(0));
        if (parts.length > 1 && !parts[parts.length - 1].isEmpty()) {
            sb.appendCodePoint(parts[parts.length - 1].codePointAt(0));
        }
        return sb.toString().toUpperCase(Locale.getDefault());
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemKeyBinding binding;

        Holder(ItemKeyBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
