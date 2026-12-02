package com.aztec.pgpforandroid.domain.crypto;

import org.bouncycastle.openpgp.PGPPrivateKey;
import org.bouncycastle.openpgp.PGPPublicKey;

/**
 * A signing (sub)key that has been unlocked with its passphrase. Obtained from
 * {@link PgpService#unlockSigner}; keep it only as long as needed.
 */
public final class UnlockedSigningKey {

    /** Decrypted private key material. */
    final PGPPrivateKey privateKey;
    /** Public part of the signing (sub)key. */
    final PGPPublicKey publicKey;
    /** Fingerprint of the primary key the signing key belongs to. */
    private final String fingerprint;

    /**
     * @param privateKey  decrypted private key
     * @param publicKey   matching public (sub)key
     * @param fingerprint fingerprint of the primary key
     */
    UnlockedSigningKey(PGPPrivateKey privateKey, PGPPublicKey publicKey, String fingerprint) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.fingerprint = fingerprint;
    }

    /**
     * Returns the fingerprint of the primary key that owns this signing key.
     *
     * @return fingerprint of the primary key that owns this signing key
     */
    public String fingerprint() {
        return fingerprint;
    }
}
