package com.aztec.pgpforandroid.ui.common;

import android.content.Intent;

import androidx.fragment.app.Fragment;

/** Opens the system share sheet. */
public final class ShareHelper {

    /** Not instantiable. */
    private ShareHelper() {
    }

    /**
     * Shares text through the system share sheet.
     *
     * @param fragment calling fragment
     * @param subject  subject (used e.g. by email apps)
     * @param text     text to share
     */
    public static void shareText(Fragment fragment, String subject, String text) {
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text);
        fragment.startActivity(Intent.createChooser(send, null));
    }
}
