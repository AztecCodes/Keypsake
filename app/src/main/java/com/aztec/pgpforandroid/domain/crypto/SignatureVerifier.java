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
import com.aztec.pgpforandroid.domain.model.TextResult;

import org.bouncycastle.openpgp.PGPCompressedData;
import org.bouncycastle.openpgp.PGPEncryptedDataList;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPMarker;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureList;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentVerifierBuilderProvider;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Verifies cleartext signed text, inline signed messages and detached signatures. */
public final class SignatureVerifier {

    private final KeyLookup keys;
    private final MessageReader reader;
    private final BcPGPContentVerifierBuilderProvider verifier = new BcPGPContentVerifierBuilderProvider();

    /**
     * @param keys   keyring used to find signer keys
     * @param reader reads inline signed messages
     */
    SignatureVerifier(KeyLookup keys, MessageReader reader) {
        this.keys = keys;
        this.reader = reader;
    }

    /**
     * Verifies a cleartext signed message or an armored signed (not encrypted) message.
     *
     * @param text pasted text
     * @return the signed text and signature status
     * @throws IOException      never in practice
     * @throws PgpUserException e.g. {@link PgpError#NO_SIGNATURE_FOUND}, {@link PgpError#ENCRYPTED_USE_DECRYPT}
     */
    public TextResult verifyText(String text) throws IOException, PgpUserException {
        if (text.contains(Armor.BEGIN_SIGNED)) return verifyClearSigned(text);
        if (text.contains(Armor.BEGIN_MESSAGE)) return verifyInlineSigned(text);
        throw new PgpUserException(PgpError.NO_SIGNATURE_FOUND);
    }

    /**
     * Verifies a detached signature (armored or binary) over data.
     *
     * @param data      the signed data
     * @param signature the signature
     * @return signature status
     * @throws IOException      on stream errors
     * @throws PgpUserException {@link PgpError#INVALID_SIGNATURE_DATA}
     */
    public SignatureResult verifyDetached(InputStream data, InputStream signature)
            throws IOException, PgpUserException {
        return verifyWith(readSignatures(signature), data);
    }

    /**
     * Verifies an armored, signed but unencrypted message ({@code gpg --sign --armor}).
     *
     * @param text pasted message
     * @return content and signature status
     * @throws IOException      never in practice
     * @throws PgpUserException if the message is encrypted or corrupted
     */
    private TextResult verifyInlineSigned(String text) throws IOException, PgpUserException {
        BcPGPObjectFactory probe = new BcPGPObjectFactory(
                PGPUtil.getDecoderStream(Armor.textStream(text, Armor.BEGIN_MESSAGE)));
        Object first = MessageReader.nextObject(probe);
        while (first instanceof PGPMarker) first = MessageReader.nextObject(probe);
        if (first instanceof PGPEncryptedDataList) throw new PgpUserException(PgpError.ENCRYPTED_USE_DECRYPT);
        try {
            // Re-read from the start so the reader sees every packet.
            BcPGPObjectFactory factory = new BcPGPObjectFactory(
                    PGPUtil.getDecoderStream(Armor.textStream(text, Armor.BEGIN_MESSAGE)));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            DecryptionResult r = reader.read(factory, out);
            return new TextResult(r.signature, out.toString(StandardCharsets.UTF_8.name()));
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.CORRUPTED, e);
        }
    }

    /**
     * Verifies a cleartext signed message ({@code -----BEGIN PGP SIGNED MESSAGE-----}).
     *
     * @param text pasted text
     * @return the signed text (dash-unescaped) and signature status
     * @throws IOException      never in practice
     * @throws PgpUserException {@link PgpError#SIGNATURE_BLOCK_MISSING} or {@link PgpError#INVALID_SIGNATURE_DATA}
     */
    private TextResult verifyClearSigned(String text) throws IOException, PgpUserException {
        String normalized = text.substring(text.indexOf(Armor.BEGIN_SIGNED))
                .replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);
        int i = 1;
        while (i < lines.length && !lines[i].trim().isEmpty()) i++; // armor headers ("Hash: ...")
        i++; // empty line separating headers and text
        List<String> body = new ArrayList<>();
        while (i < lines.length && !lines[i].trim().equals(Armor.BEGIN_SIGNATURE)) {
            String line = lines[i];
            if (line.startsWith("- ")) line = line.substring(2);
            body.add(SignatureCreator.stripTrailingWhitespace(line));
            i++;
        }
        if (i >= lines.length) throw new PgpUserException(PgpError.SIGNATURE_BLOCK_MISSING);
        StringBuilder sigBlock = new StringBuilder();
        for (; i < lines.length; i++) {
            sigBlock.append(lines[i]).append('\n');
            if (lines[i].trim().equals(Armor.END_SIGNATURE)) break;
        }
        PGPSignatureList sigs = readSignatures(
                new ByteArrayInputStream(sigBlock.toString().getBytes(StandardCharsets.US_ASCII)));
        byte[] signedBytes = String.join("\r\n", body).getBytes(StandardCharsets.UTF_8);
        SignatureResult result = verifyWith(sigs, new ByteArrayInputStream(signedBytes));
        return new TextResult(result, String.join("\n", body));
    }

    /**
     * Checks the first signature made by a known key against the data.
     *
     * @param sigs signatures
     * @param data signed data
     * @return signature status
     * @throws IOException on stream errors
     */
    private SignatureResult verifyWith(PGPSignatureList sigs, InputStream data) throws IOException {
        PGPSignature chosen = null;
        PGPPublicKeyRing ring = null;
        long firstKeyId = 0;
        for (PGPSignature sig : sigs) {
            if (firstKeyId == 0) firstKeyId = sig.getKeyID();
            PGPPublicKeyRing r = keys.publicRingForKeyId(sig.getKeyID());
            if (r != null) {
                chosen = sig;
                ring = r;
                break;
            }
        }
        if (chosen == null) {
            Date at = sigs.isEmpty() ? null : sigs.get(0).getCreationTime();
            return SignatureResult.unknownKey(firstKeyId, at);
        }
        try {
            chosen.init(verifier, ring.getPublicKey(chosen.getKeyID()));
            byte[] buf = new byte[Armor.BUFFER];
            int n;
            while ((n = data.read(buf)) != -1) chosen.update(buf, 0, n);
            return SignatureResults.of(chosen.verify(), chosen, ring);
        } catch (PGPException e) {
            return SignatureResults.invalid(ring, chosen.getKeyID(), chosen.getCreationTime());
        }
    }

    /**
     * Parses a signature (armored or binary, possibly compressed).
     *
     * @param in signature data
     * @return the signatures
     * @throws PgpUserException {@link PgpError#INVALID_SIGNATURE_DATA}
     */
    private PGPSignatureList readSignatures(InputStream in) throws PgpUserException {
        try {
            BcPGPObjectFactory factory = new BcPGPObjectFactory(PGPUtil.getDecoderStream(in));
            Object o = factory.nextObject();
            while (o instanceof PGPMarker) o = factory.nextObject();
            if (o instanceof PGPCompressedData) {
                factory = new BcPGPObjectFactory(((PGPCompressedData) o).getDataStream());
                o = factory.nextObject();
            }
            if (o instanceof PGPSignatureList && !((PGPSignatureList) o).isEmpty()) {
                return (PGPSignatureList) o;
            }
        } catch (IOException | PGPException | RuntimeException e) {
            throw new PgpUserException(PgpError.INVALID_SIGNATURE_DATA, e);
        }
        throw new PgpUserException(PgpError.INVALID_SIGNATURE_DATA);
    }
}
