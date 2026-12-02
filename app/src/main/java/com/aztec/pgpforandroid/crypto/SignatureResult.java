package com.aztec.pgpforandroid.crypto;

import java.util.Date;
import java.util.Locale;

/** Outcome of a signature check. */
public final class SignatureResult {

    public enum Status {
        /** The data carried no signature. */
        NOT_SIGNED,
        /** Signature is cryptographically valid and made by a key in the keyring. */
        VALID,
        /** Signature does not match the data (tampered or corrupted). */
        INVALID,
        /** Signed by a key that is not in the keyring, so it can't be checked. */
        UNKNOWN_KEY
    }

    public final Status status;
    /** Primary user ID of the signer, if known. */
    public final String signer;
    /** Fingerprint of the signer's primary key, if known. */
    public final String signerFingerprint;
    /** Key ID from the signature (hex). */
    public final String keyId;
    public final Date signedAt;
    /** Signer key is revoked or expired (signature is still mathematically valid). */
    public final boolean signerKeyNotValid;

    SignatureResult(Status status, String signer, String signerFingerprint, long keyId,
                    Date signedAt, boolean signerKeyNotValid) {
        this.status = status;
        this.signer = signer;
        this.signerFingerprint = signerFingerprint;
        this.keyId = keyId == 0 ? null : String.format(Locale.ROOT, "%016X", keyId);
        this.signedAt = signedAt;
        this.signerKeyNotValid = signerKeyNotValid;
    }

    static SignatureResult notSigned() {
        return new SignatureResult(Status.NOT_SIGNED, null, null, 0, null, false);
    }

    static SignatureResult unknownKey(long keyId, Date signedAt) {
        return new SignatureResult(Status.UNKNOWN_KEY, null, null, keyId, signedAt, false);
    }

    public boolean isValid() {
        return status == Status.VALID;
    }
}
