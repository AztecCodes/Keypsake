package com.aztec.pgpforandroid.domain.model;

/** Decrypted or verified text together with its signature status. */
public final class TextResult {

    /** Signature status of the text. */
    public final SignatureResult signature;
    /** The decrypted or signed text. */
    public final String text;

    /**
     * Creates a new {@code TextResult}.
     *
     * @param signature signature status
     * @param text      the text
     */
    public TextResult(SignatureResult signature, String text) {
        this.signature = signature;
        this.text = text;
    }
}
