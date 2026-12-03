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

import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;

import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureGenerator;
import org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Creates cleartext signatures for text and detached signatures for files (SHA-512). */
public final class SignatureCreator {

    private final SecureRandom random;

    /**
     * Creates a new {@code SignatureCreator}.
     *
     * @param random randomness source (needed by some signature algorithms)
     */
    public SignatureCreator(SecureRandom random) {
        this.random = random;
    }

    /**
     * Creates a cleartext signed message: the readable text followed by a signature block.
     *
     * @param text the text to sign; trailing whitespace and trailing empty lines are removed
     * @param key  unlocked signing key
     * @return the signed message
     * @throws IOException      never in practice
     * @throws PgpUserException {@link PgpError#SIGNING_FAILED}
     */
    public String clearSign(String text, UnlockedSigningKey key) throws IOException, PgpUserException {
        List<String> lines = canonicalLines(text);
        try {
            PGPSignatureGenerator gen = generator(key, PGPSignature.CANONICAL_TEXT_DOCUMENT);
            gen.update(String.join("\r\n", lines).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            sb.append(Armor.BEGIN_SIGNED).append('\n').append("Hash: SHA512\n\n");
            for (String line : lines) {
                if (line.startsWith("-")) sb.append("- "); // dash escaping
                sb.append(line).append('\n');
            }
            sb.append(Armor.armor(gen.generate().getEncoded()));
            return sb.toString();
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.SIGNING_FAILED, e);
        }
    }

    /**
     * Creates a detached signature over a stream.
     *
     * @param data   the data to sign
     * @param sigOut receives the signature
     * @param key    unlocked signing key
     * @param armor  ASCII armored ({@code .asc}) instead of binary ({@code .sig})
     * @throws IOException      on read/write errors
     * @throws PgpUserException {@link PgpError#SIGNING_FAILED}
     */
    public void signDetached(InputStream data, OutputStream sigOut, UnlockedSigningKey key, boolean armor)
            throws IOException, PgpUserException {
        try {
            PGPSignatureGenerator gen = generator(key, PGPSignature.BINARY_DOCUMENT);
            byte[] buf = new byte[Armor.BUFFER];
            int n;
            while ((n = data.read(buf)) != -1) gen.update(buf, 0, n);
            byte[] sig = gen.generate().getEncoded();
            if (armor) {
                sigOut.write(Armor.armor(sig).getBytes(StandardCharsets.US_ASCII));
            } else {
                sigOut.write(sig);
            }
        } catch (PGPException e) {
            throw new PgpUserException(PgpError.SIGNING_FAILED, e);
        }
    }

    /**
     * Creates an initialized signature generator (also used for signed messages).
     *
     * @param key  unlocked signing key
     * @param type signature type, e.g. {@link PGPSignature#BINARY_DOCUMENT}
     * @return generator ready for {@code update()}
     * @throws PGPException if Bouncy Castle fails
     */
    PGPSignatureGenerator generator(UnlockedSigningKey key, int type) throws PGPException {
        PGPSignatureGenerator gen = new PGPSignatureGenerator(
                new BcPGPContentSignerBuilder(key.publicKey.getAlgorithm(), HashAlgorithmTags.SHA512)
                        .setSecureRandom(random),
                key.publicKey);
        gen.init(type, key.privateKey);
        PGPSignatureSubpacketGenerator attrs = new PGPSignatureSubpacketGenerator();
        attrs.setSignatureCreationTime(false, new Date());
        attrs.setIssuerFingerprint(false, key.publicKey);
        gen.setHashedSubpackets(attrs.generate());
        return gen;
    }

    /**
     * Splits text into lines, strips trailing whitespace and trailing empty lines (as required for
     * cleartext signatures).
     *
     * @param text input text with any line endings
     * @return canonical lines
     */
    static List<String> canonicalLines(String text) {
        String[] raw = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        List<String> lines = new ArrayList<>();
        for (String l : raw) lines.add(stripTrailingWhitespace(l));
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);
        return lines;
    }

    /**
     * @param s a line
     * @return the line without trailing spaces and tabs
     */
    static String stripTrailingWhitespace(String s) {
        int end = s.length();
        while (end > 0 && (s.charAt(end - 1) == ' ' || s.charAt(end - 1) == '\t')) end--;
        return s.substring(0, end);
    }
}
