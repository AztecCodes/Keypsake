package com.aztec.pgpforandroid.ui.common;

import androidx.annotation.Nullable;

import com.aztec.pgpforandroid.crypto.SignatureResult;

/** Result shown in the output card of the text based screens. */
public final class Output {

    public final String text;
    /** True if {@link #text} is decrypted plaintext (flagged as sensitive when copied). */
    public final boolean sensitive;
    @Nullable
    public final SignatureResult signature;

    public Output(String text, boolean sensitive, @Nullable SignatureResult signature) {
        this.text = text;
        this.sensitive = sensitive;
        this.signature = signature;
    }
}
