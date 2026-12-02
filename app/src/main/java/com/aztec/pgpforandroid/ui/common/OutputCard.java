package com.aztec.pgpforandroid.ui.common;

import android.view.View;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.ViewOutputBinding;

/** Binds the shared "Result" card (text, signature status, copy/share). */
public final class OutputCard {

    private OutputCard() {
    }

    public static void bind(Fragment fragment, ViewOutputBinding b, @Nullable Output out, Runnable onClose) {
        if (out == null) {
            b.getRoot().setVisibility(View.GONE);
            return;
        }
        b.getRoot().setVisibility(View.VISIBLE);
        b.outputText.setText(out.text);
        b.outputText.setVisibility(out.text.isEmpty() ? View.GONE : View.VISIBLE);
        b.copy.setVisibility(out.text.isEmpty() ? View.GONE : View.VISIBLE);
        b.share.setVisibility(out.text.isEmpty() || out.sensitive ? View.GONE : View.VISIBLE);
        UiUtils.bindSignature(b.signature, out.signature);
        b.copy.setOnClickListener(v -> UiUtils.copy(fragment, "PGP", out.text, out.sensitive));
        b.share.setOnClickListener(v -> UiUtils.shareText(fragment, fragment.getString(R.string.app_name), out.text));
        b.close.setOnClickListener(v -> onClose.run());
    }
}
