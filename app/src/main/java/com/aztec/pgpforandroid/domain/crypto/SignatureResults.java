/*
 * Keypsake – OpenPGP for Android
 * Copyright (C) 2020-2026 AztecCodes
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. It is distributed WITHOUT ANY WARRANTY; see the
 * LICENSE file for details.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.aztec.pgpforandroid.domain.crypto;

import com.aztec.pgpforandroid.domain.model.SignatureResult;

import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSignature;

import java.util.Date;

/** Builds {@link SignatureResult}s including signer details. */
final class SignatureResults {

    /** Not instantiable. */
    private SignatureResults() {
    }

    /**
     * @param valid result of the cryptographic check
     * @param sig   the signature
     * @param ring  the signer's key
     * @return VALID (with a warning flag if the key was not valid at signing time or is revoked)
     *         or INVALID
     */
    static SignatureResult of(boolean valid, PGPSignature sig, PGPPublicKeyRing ring) {
        if (!valid) return invalid(ring, sig.getKeyID(), sig.getCreationTime());
        KeyAnalyzer.Analysis atSigning = KeyAnalyzer.analyze(ring, sig.getCreationTime());
        KeyAnalyzer.Analysis now = KeyAnalyzer.analyze(ring, new Date());
        boolean notValid = !atSigning.canSignWith(sig.getKeyID()) || now.revoked;
        return new SignatureResult(SignatureResult.Status.VALID, atSigning.primaryUserId,
                KeyRings.fingerprintOf(ring.getPublicKey()), sig.getKeyID(), sig.getCreationTime(), notValid);
    }

    /**
     * @param ring  the claimed signer's key, may be {@code null}
     * @param keyId key ID from the signature
     * @param at    signature time, may be {@code null}
     * @return an INVALID result
     */
    static SignatureResult invalid(PGPPublicKeyRing ring, long keyId, Date at) {
        String fp = ring != null ? KeyRings.fingerprintOf(ring.getPublicKey()) : null;
        String uid = ring != null ? KeyAnalyzer.analyze(ring, new Date()).primaryUserId : null;
        return new SignatureResult(SignatureResult.Status.INVALID, uid, fp, keyId, at, false);
    }
}
