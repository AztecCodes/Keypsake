package com.aztec.pgpforandroid.qr;

/** A scanned QR code can't be used as a key. The {@link Reason} is translated by the UI. */
public class QrCodeException extends IllegalArgumentException {

    /** Why the code was rejected. */
    public enum Reason {
        /** The code only contains a fingerprint ({@code OPENPGP4FPR:}), not the key. */
        FINGERPRINT_ONLY,
        /** The code is unrelated (URL, text, ...). */
        NOT_A_KEY,
        /** The frame structure or compression is broken. */
        DAMAGED,
        /** All frames were received but the checksum does not match. */
        CHECKSUM_MISMATCH,
        /** Created by a newer, incompatible app version. */
        UNSUPPORTED_VERSION,
        /** Decompressed payload exceeds the safety limit. */
        TOO_LARGE
    }

    private final Reason reason;

    /**
     * Creates a new {@code QrCodeException}.
     *
     * @param reason why the code was rejected
     */
    public QrCodeException(Reason reason) {
        super("Invalid key QR code: " + reason);
        this.reason = reason;
    }

    /**
     * Creates a new {@code QrCodeException}.
     *
     * @param reason why the code was rejected
     * @param cause  underlying exception
     */
    public QrCodeException(Reason reason, Throwable cause) {
        super("Invalid key QR code: " + reason, cause);
        this.reason = reason;
    }

    /**
     * Returns why the code was rejected.
     *
     * @return why the code was rejected
     */
    public Reason getReason() {
        return reason;
    }
}
