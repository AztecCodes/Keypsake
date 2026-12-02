package com.aztec.pgpforandroid.ui.common;

import androidx.annotation.Nullable;
import androidx.core.util.Consumer;

import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Exposed dropdown menu for choosing a key. Keys are identified by fingerprint, so the selection
 * survives list updates and works with keys that share a name or have no email address.
 */
public final class KeyDropdown {

    private final TextInputLayout layout;
    private final MaterialAutoCompleteTextView view;
    private final String noneLabel;
    private final Consumer<String> onChange;
    private final List<KeyInfo> keys = new ArrayList<>();
    private String selected;

    /**
     * @param noneLabel if not null, an extra first entry that selects "no key" ({@code null})
     */
    public KeyDropdown(TextInputLayout layout, @Nullable String noneLabel, Consumer<String> onChange) {
        this.layout = layout;
        this.view = (MaterialAutoCompleteTextView) layout.getEditText();
        this.noneLabel = noneLabel;
        this.onChange = onChange;
        view.setOnItemClickListener((parent, v, position, id) -> {
            int index = noneLabel != null ? position - 1 : position;
            String fp = index >= 0 && index < keys.size() ? keys.get(index).fingerprint : null;
            setSelected(fp, true);
        });
    }

    /** Replaces the list; keeps the selection if the key still exists. */
    public void setKeys(List<KeyInfo> newKeys, @Nullable String preferred) {
        keys.clear();
        keys.addAll(newKeys);
        List<String> labels = new ArrayList<>();
        if (noneLabel != null) labels.add(noneLabel);
        for (KeyInfo k : keys) labels.add(label(k));
        view.setSimpleItems(labels.toArray(new String[0]));
        layout.setEnabled(!labels.isEmpty());

        String want = preferred != null ? preferred : selected;
        if (find(want) == null) want = noneLabel != null || keys.isEmpty() ? null : keys.get(0).fingerprint;
        setSelected(want, !equals(want, selected));
    }

    @Nullable
    public String selected() {
        return selected;
    }

    public boolean isEmpty() {
        return keys.isEmpty();
    }

    private void setSelected(String fp, boolean notify) {
        selected = fp;
        KeyInfo k = find(fp);
        view.setText(k != null ? label(k) : (noneLabel != null ? noneLabel : ""), false);
        layout.setError(null);
        if (notify && onChange != null) onChange.accept(fp);
    }

    private KeyInfo find(String fp) {
        if (fp == null) return null;
        for (KeyInfo k : keys) if (k.fingerprint.equals(fp)) return k;
        return null;
    }

    /** "Name · 1A2B3C4D" (the short key ID tells apart keys with the same name). */
    private static String label(KeyInfo k) {
        String id = k.keyId();
        String who = !k.name.isEmpty() ? k.name : k.email;
        return who + "  ·  " + id.substring(id.length() - 8);
    }

    private static boolean equals(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }
}
