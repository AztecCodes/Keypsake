package com.aztec.pgpforandroid.crypto;

/** Outcome of a decryption (or of reading a signed, unencrypted message). */
public final class DecryptionResult {

    /** File name stored in the message, may be empty. */
    public final String fileName;
    public final SignatureResult signature;

    DecryptionResult(String fileName, SignatureResult signature) {
        this.fileName = fileName == null ? "" : fileName;
        this.signature = signature;
    }
}
