package com.aztec.pgpforandroid.ui.common;

import androidx.annotation.Nullable;

import com.aztec.pgpforandroid.domain.model.SignatureResult;

/** Result shown in the output card of the text based screens. */
public final class Output {

    /** The resulting text (ciphertext, plaintext or signed text). */
    public final String text;
    /** True if {@link #text} is decrypted plaintext (flagged as sensitive, not shareable). */
    public final boolean sensitive;
    /** Signature status, or {@code null} to hide the status card. */
    @Nullable
    public final SignatureResult signature;

    /**
     * Creates a new {@code Output}.
     *
     * @param text      the text
     * @param sensitive decrypted plaintext
     * @param signature signature status or {@code null}
     */
    public Output(String text, boolean sensitive, @Nullable SignatureResult signature) {
        this.text = text;
        this.sensitive = sensitive;
        this.signature = signature;
    }
}
