package com.aztec.pgpforandroid.ui.common;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;

/** Copying to and reading from the clipboard. */
public final class ClipboardHelper {

    /** Not instantiable. */
    private ClipboardHelper() {
    }

    /**
     * Copies text. Sensitive content (decrypted text) is flagged so the system hides it in the
     * clipboard preview.
     *
     * @param fragment  calling fragment (for context and confirmation snackbar)
     * @param label     clip label
     * @param text      text to copy
     * @param sensitive hide in clipboard previews
     */
    public static void copy(Fragment fragment, String label, String text, boolean sensitive) {
        ClipboardManager cm = ContextCompat.getSystemService(fragment.requireContext(), ClipboardManager.class);
        if (cm == null) return;
        ClipData clip = ClipData.newPlainText(label, text);
        if (sensitive) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(Build.VERSION.SDK_INT >= 33
                    ? ClipDescription.EXTRA_IS_SENSITIVE : "android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(extras);
        }
        cm.setPrimaryClip(clip);
        // Android 13+ shows its own confirmation.
        if (Build.VERSION.SDK_INT < 33) Snackbars.show(fragment, fragment.getString(R.string.copied));
    }

    /**
     * Reads text from the clipboard.
     *
     * @param context any context
     * @return the clipboard's text, or {@code null} if empty
     */
    @Nullable
    public static String read(Context context) {
        ClipboardManager cm = ContextCompat.getSystemService(context, ClipboardManager.class);
        if (cm == null || !cm.hasPrimaryClip()) return null;
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return null;
        CharSequence text = clip.getItemAt(0).coerceToText(context);
        return text == null ? null : text.toString();
    }
}
