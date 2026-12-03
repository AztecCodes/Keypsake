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

import com.aztec.pgpforandroid.domain.keyring.KeyLookup;
import com.aztec.pgpforandroid.domain.model.DecryptionResult;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.domain.model.SignatureResult;

import org.bouncycastle.openpgp.PGPCompressedData;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPLiteralData;
import org.bouncycastle.openpgp.PGPOnePassSignature;
import org.bouncycastle.openpgp.PGPOnePassSignatureList;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureList;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentVerifierBuilderProvider;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Reads the inner layers of an OpenPGP message (compression, one-pass signatures, literal data,
 * trailing signatures), writes the content to an output stream and verifies the signature.
 * Used for decrypted messages and for signed-only messages.
 */
final class MessageReader {

    private final KeyLookup keys;
    private final BcPGPContentVerifierBuilderProvider verifier = new BcPGPContentVerifierBuilderProvider();

    /**
     * @param keys keyring used to find signer keys
     */
    MessageReader(KeyLookup keys) {
        this.keys = keys;
    }

    /** Mutable state while walking through the packets. */
    private static final class State {
        /** One-pass signature with a known key, if any. */
        PGPOnePassSignature ops;
        /** Old-style signature placed before the data, with a known key. */
        PGPSignature prefixSig;
        /** The signer's key, if known. */
        PGPPublicKeyRing signerRing;
        /** Key ID of the (first) signer. */
        long signerKeyId;
        /** Whether any signature packet was seen. */
        boolean signed;
        /** Whether the literal data was read. */
        boolean literalSeen;
        /** File name from the literal data packet. */
        String fileName;
        /** Result once the signature was checked. */
        SignatureResult signature;
    }

    /**
     * Reads the message.
     *
     * @param factory object factory positioned at the first inner packet
     * @param out     receives the message content
     * @return file name and signature status
     * @throws IOException      on stream errors
     * @throws PgpUserException {@link PgpError#CORRUPTED} or {@link PgpError#NO_DATA}
     * @throws PGPException     on low-level OpenPGP errors
     */
    DecryptionResult read(BcPGPObjectFactory factory, OutputStream out)
            throws IOException, PgpUserException, PGPException {
        State s = new State();
        Object o = nextObject(factory);
        while (o != null) {
            if (o instanceof PGPCompressedData) {
                factory = new BcPGPObjectFactory(((PGPCompressedData) o).getDataStream());
            } else if (o instanceof PGPOnePassSignatureList) {
                onOnePassSignatures((PGPOnePassSignatureList) o, s);
            } else if (o instanceof PGPSignatureList) {
                onSignatures((PGPSignatureList) o, s);
            } else if (o instanceof PGPLiteralData) {
                onLiteralData((PGPLiteralData) o, out, s);
            }
            o = nextObject(factory);
        }
        if (!s.literalSeen) throw new PgpUserException(PgpError.NO_DATA);
        if (s.signature == null) {
            if (!s.signed) {
                s.signature = SignatureResult.notSigned();
            } else if (s.signerRing == null) {
                s.signature = SignatureResult.unknownKey(s.signerKeyId, null);
            } else {
                s.signature = SignatureResults.invalid(s.signerRing, s.signerKeyId, null); // OPS without signature
            }
        }
        return new DecryptionResult(s.fileName, s.signature);
    }

    /**
     * Picks the first one-pass signature made by a known key and prepares it for hashing.
     *
     * @param list one-pass signatures
     * @param s    state
     * @throws IOException  if the keyring can't be read
     * @throws PGPException on initialization errors
     */
    private void onOnePassSignatures(PGPOnePassSignatureList list, State s) throws IOException, PGPException {
        s.signed = true;
        for (int i = 0; i < list.size() && s.ops == null; i++) {
            PGPOnePassSignature candidate = list.get(i);
            if (s.signerKeyId == 0) s.signerKeyId = candidate.getKeyID();
            PGPPublicKeyRing ring = keys.publicRingForKeyId(candidate.getKeyID());
            if (ring != null) {
                candidate.init(verifier, ring.getPublicKey(candidate.getKeyID()));
                s.ops = candidate;
                s.signerRing = ring;
                s.signerKeyId = candidate.getKeyID();
            }
        }
    }

    /**
     * Handles signature packets: before the data (old style) they are prepared for hashing,
     * after the data they complete a one-pass signature.
     *
     * @param list signatures
     * @param s    state
     * @throws IOException  if the keyring can't be read
     * @throws PGPException on verification errors
     */
    private void onSignatures(PGPSignatureList list, State s) throws IOException, PGPException {
        if (!s.literalSeen) {
            s.signed = true;
            for (PGPSignature sig : list) {
                if (s.prefixSig != null) break;
                if (s.signerKeyId == 0) s.signerKeyId = sig.getKeyID();
                PGPPublicKeyRing ring = keys.publicRingForKeyId(sig.getKeyID());
                if (ring != null) {
                    sig.init(verifier, ring.getPublicKey(sig.getKeyID()));
                    s.prefixSig = sig;
                    s.signerRing = ring;
                    s.signerKeyId = sig.getKeyID();
                }
            }
        } else if (s.ops != null && s.signature == null) {
            s.signature = SignatureResults.invalid(s.signerRing, s.signerKeyId, null);
            for (PGPSignature sig : list) {
                if (sig.getKeyID() == s.ops.getKeyID()) {
                    s.signature = SignatureResults.of(s.ops.verify(sig), sig, s.signerRing);
                    break;
                }
            }
        }
    }

    /**
     * Streams the content to {@code out} while hashing it for the signature check.
     *
     * @param ld  literal data packet
     * @param out target
     * @param s   state
     * @throws IOException  on stream errors
     * @throws PGPException on verification errors
     */
    private void onLiteralData(PGPLiteralData ld, OutputStream out, State s) throws IOException, PGPException {
        s.fileName = ld.getFileName();
        InputStream data = ld.getInputStream();
        byte[] buf = new byte[Armor.BUFFER];
        int n;
        while ((n = data.read(buf)) != -1) {
            out.write(buf, 0, n);
            if (s.ops != null) s.ops.update(buf, 0, n);
            if (s.prefixSig != null) s.prefixSig.update(buf, 0, n);
        }
        s.literalSeen = true;
        if (s.prefixSig != null) s.signature = SignatureResults.of(s.prefixSig.verify(), s.prefixSig, s.signerRing);
    }

    /**
     * Reads the next packet, converting parser errors into a user-facing error.
     *
     * @param factory object factory
     * @return the next object or {@code null} at the end
     * @throws PgpUserException {@link PgpError#CORRUPTED}
     */
    static Object nextObject(BcPGPObjectFactory factory) throws PgpUserException {
        try {
            return factory.nextObject();
        } catch (IOException | RuntimeException e) {
            throw new PgpUserException(PgpError.CORRUPTED, e);
        }
    }
}
