package com.aztec.pgpforandroid.domain.model;

/** Outcome of a decryption, or of reading a signed but unencrypted message. */
public final class DecryptionResult {

    /** File name stored in the message, may be empty. */
    public final String fileName;
    /** Signature status of the message. */
    public final SignatureResult signature;

    /**
     * Creates a new {@code DecryptionResult}.
     *
     * @param fileName  file name stored in the literal data packet, may be {@code null}
     * @param signature signature status
     */
    public DecryptionResult(String fileName, SignatureResult signature) {
        this.fileName = fileName == null ? "" : fileName;
        this.signature = signature;
    }
}
