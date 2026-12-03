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
package com.aztec.pgpforandroid.data.keyring;

import com.aztec.pgpforandroid.domain.crypto.Armor;
import com.aztec.pgpforandroid.domain.crypto.KeyAnalyzer;
import com.aztec.pgpforandroid.domain.crypto.KeyRings;
import com.aztec.pgpforandroid.domain.keyring.KeyLookup;
import com.aztec.pgpforandroid.domain.model.ImportResult;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;

import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The keyring: stores public and secret key rings in two files in app-private storage and is the
 * single source of truth for keys.
 *
 * <p>Secret keys stay encrypted with the user's passphrase at rest. Everything is loaded lazily
 * and cached in memory. All methods are thread-safe and blocking (call them in the background).
 */
public final class KeyRepository implements KeyLookup {

    private static final int MAX_IMPORT_BYTES = 10 * 1024 * 1024;
    private static final Pattern ARMOR_BLOCK = Pattern.compile(
            "-----BEGIN PGP (PUBLIC|PRIVATE) KEY BLOCK-----.*?-----END PGP \\1 KEY BLOCK-----", Pattern.DOTALL);

    private final File publicFile;
    private final File secretFile;

    /** Keyed by upper-case hex fingerprint of the primary key; {@code null} until loaded. */
    private Map<String, PGPPublicKeyRing> publicRings;
    /** Keyed by upper-case hex fingerprint of the primary key; {@code null} until loaded. */
    private Map<String, PGPSecretKeyRing> secretRings;

    /**
     * Creates a new {@code KeyRepository}.
     *
     * @param directory directory for the keyring files (created if missing)
     */
    public KeyRepository(File directory) {
        //noinspection ResultOfMethodCallIgnored
        directory.mkdirs();
        this.publicFile = new File(directory, "pubring.pgp");
        this.secretFile = new File(directory, "secring.pgp");
    }

    // ------------------------------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------------------------------

    /**
     * Returns all keys, key pairs first, then sorted by name.
     *
     * @return all keys, key pairs first, then sorted by name
     * @throws IOException if the keyring can't be read
     */
    public synchronized List<KeyInfo> listKeys() throws IOException {
        load();
        Date now = new Date();
        List<KeyInfo> result = new ArrayList<>();
        for (Map.Entry<String, PGPPublicKeyRing> e : publicRings.entrySet()) {
            result.add(KeyAnalyzer.describe(e.getValue(), secretRings.get(e.getKey()), now));
        }
        result.sort(Comparator.<KeyInfo, Boolean>comparing(k -> !k.hasSecret)
                .thenComparing(k -> (k.name.isEmpty() ? k.email : k.name).toLowerCase(Locale.ROOT)));
        return result;
    }

    /**
     * Looks up the private key of a key, if present.
     *
     * @param fingerprint primary key fingerprint
     * @return the key's summary
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException {@link PgpError#KEY_NOT_FOUND}
     */
    public synchronized KeyInfo info(String fingerprint) throws IOException, PgpUserException {
        return KeyAnalyzer.describe(publicRing(fingerprint), secretRingOrNull(fingerprint), new Date());
    }

    /** {@inheritDoc} */
    @Override
    public synchronized PGPPublicKeyRing publicRing(String fingerprint) throws IOException, PgpUserException {
        load();
        PGPPublicKeyRing ring = publicRings.get(KeyRings.normalize(fingerprint));
        if (ring == null) throw new PgpUserException(PgpError.KEY_NOT_FOUND);
        return ring;
    }

    /** {@inheritDoc} */
    @Override
    public synchronized PGPSecretKeyRing secretRing(String fingerprint) throws IOException, PgpUserException {
        PGPSecretKeyRing ring = secretRingOrNull(fingerprint);
        if (ring == null) throw new PgpUserException(PgpError.NO_SECRET_KEY);
        return ring;
    }

    /**
     * Looks up the private key of a key, if present.
     *
     * @param fingerprint primary key fingerprint
     * @return the secret key ring, or {@code null} if only the public key is known
     * @throws IOException if the keyring can't be read
     */
    public synchronized PGPSecretKeyRing secretRingOrNull(String fingerprint) throws IOException {
        load();
        return secretRings.get(KeyRings.normalize(fingerprint));
    }

    /** {@inheritDoc} */
    @Override
    public synchronized PGPPublicKeyRing publicRingForKeyId(long keyId) throws IOException {
        load();
        for (PGPPublicKeyRing ring : publicRings.values()) {
            if (ring.getPublicKey(keyId) != null) return ring;
        }
        return null;
    }

    /** {@inheritDoc} */
    @Override
    public synchronized PGPSecretKeyRing secretRingForKeyId(long keyId) throws IOException {
        load();
        for (PGPSecretKeyRing ring : secretRings.values()) {
            if (ring.getSecretKey(keyId) != null) return ring;
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------
    // Modifications
    // ------------------------------------------------------------------------------------------

    /**
     * Stores a freshly generated key pair.
     *
     * @param secret the new secret key ring
     * @return its fingerprint
     * @throws IOException if the keyring can't be written
     */
    public synchronized String addKeyPair(PGPSecretKeyRing secret) throws IOException {
        load();
        String fp = KeyRings.fingerprintOf(secret.getPublicKey());
        secretRings.put(fp, secret);
        publicRings.put(fp, KeyRings.publicRingOf(secret));
        save();
        return fp;
    }

    /**
     * Replaces a key pair after it was edited (expiration, passphrase, revocation). The public
     * key is merged with the stored copy, so signatures by others are kept.
     *
     * @param secret the edited secret key ring
     * @return its fingerprint
     * @throws IOException if the keyring can't be written
     */
    public synchronized String updateKeyPair(PGPSecretKeyRing secret) throws IOException {
        load();
        String fp = KeyRings.fingerprintOf(secret.getPublicKey());
        PGPPublicKeyRing pub = KeyRings.publicRingOf(secret);
        PGPPublicKeyRing existing = publicRings.get(fp);
        secretRings.put(fp, secret);
        publicRings.put(fp, existing != null ? merge(existing, pub) : pub);
        save();
        return fp;
    }

    /**
     * Imports all public and/or secret keys found in the data (ASCII armored or binary, several
     * keys/blocks allowed). Existing public keys are merged with the imported copy.
     *
     * @param data key data
     * @return what was imported
     * @throws IOException      on read/write errors
     * @throws PgpUserException {@link PgpError#NO_KEY_IN_DATA}, {@link PgpError#INVALID_KEY_DATA},
     *                          {@link PgpError#IMPORT_TOO_LARGE}
     */
    public synchronized ImportResult importKeys(InputStream data) throws IOException, PgpUserException {
        List<Object> objects = parse(readLimited(data));
        if (objects.isEmpty()) throw new PgpUserException(PgpError.NO_KEY_IN_DATA);

        load();
        ImportResult result = new ImportResult();
        for (Object o : objects) {
            PGPPublicKeyRing pub;
            if (o instanceof PGPSecretKeyRing) {
                PGPSecretKeyRing secret = (PGPSecretKeyRing) o;
                secretRings.put(KeyRings.fingerprintOf(secret.getPublicKey()), secret);
                result.secretKeys++;
                pub = KeyRings.publicRingOf(secret);
            } else {
                pub = (PGPPublicKeyRing) o;
            }
            String fp = KeyRings.fingerprintOf(pub.getPublicKey());
            PGPPublicKeyRing existing = publicRings.get(fp);
            if (existing != null) {
                pub = merge(existing, pub);
                if (!result.updated.contains(fp) && !result.imported.contains(fp)) result.updated.add(fp);
            } else if (!result.imported.contains(fp)) {
                result.imported.add(fp);
            }
            publicRings.put(fp, pub);
        }
        save();
        return result;
    }

    /**
     * Deletes a key (public and, if present, secret part).
     *
     * @param fingerprint primary key fingerprint
     * @throws IOException if the keyring can't be written
     */
    public synchronized void delete(String fingerprint) throws IOException {
        load();
        String fp = KeyRings.normalize(fingerprint);
        publicRings.remove(fp);
        secretRings.remove(fp);
        save();
    }

    // ------------------------------------------------------------------------------------------
    // Export
    // ------------------------------------------------------------------------------------------

    /**
     * Exports a public key as text.
     *
     * @param fingerprint primary key fingerprint
     * @return ASCII armored public key
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException {@link PgpError#KEY_NOT_FOUND}
     */
    public String exportPublicArmored(String fingerprint) throws IOException, PgpUserException {
        return Armor.armor(publicRing(fingerprint).getEncoded());
    }

    /**
     * Exports a public key in compact form.
     *
     * @param fingerprint primary key fingerprint
     * @return compact binary public key without third-party certifications (for QR codes)
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException {@link PgpError#KEY_NOT_FOUND}
     */
    public byte[] exportPublicMinimal(String fingerprint) throws IOException, PgpUserException {
        return KeyRings.stripThirdPartySignatures(publicRing(fingerprint)).getEncoded();
    }

    /**
     * Exports a private key for backup.
     *
     * @param fingerprint primary key fingerprint
     * @return ASCII armored secret key (still protected by its passphrase)
     * @throws IOException      if the keyring can't be read
     * @throws PgpUserException {@link PgpError#NO_SECRET_KEY}
     */
    public String exportSecretArmored(String fingerprint) throws IOException, PgpUserException {
        return Armor.armor(secretRing(fingerprint).getEncoded());
    }

    // ------------------------------------------------------------------------------------------
    // Parsing and persistence
    // ------------------------------------------------------------------------------------------

    /**
     * Merges two copies of the same public key (new signatures, user IDs, subkeys).
     *
     * @param existing stored copy
     * @param imported imported copy
     * @return merged ring, or the imported copy if merging is impossible
     */
    private static PGPPublicKeyRing merge(PGPPublicKeyRing existing, PGPPublicKeyRing imported) {
        try {
            return PGPPublicKeyRing.join(existing, imported, true, true);
        } catch (PGPException | IllegalArgumentException e) {
            return imported;
        }
    }

    /**
     * Parses all key rings in armored (possibly several blocks with text in between) or binary data.
     *
     * @param bytes raw data
     * @return public and secret key rings
     * @throws IOException      never in practice
     * @throws PgpUserException {@link PgpError#INVALID_KEY_DATA}
     */
    private static List<Object> parse(byte[] bytes) throws IOException, PgpUserException {
        List<Object> objects = new ArrayList<>();
        Matcher m = ARMOR_BLOCK.matcher(new String(bytes, StandardCharsets.ISO_8859_1));
        boolean armored = false;
        while (m.find()) {
            armored = true;
            parseKeyObjects(m.group().getBytes(StandardCharsets.ISO_8859_1), objects);
        }
        if (!armored) parseKeyObjects(bytes, objects);
        return objects;
    }

    /**
     * Parses key rings from one armored block or binary data.
     *
     * @param data data
     * @param out  receives the key rings
     * @throws IOException      never in practice
     * @throws PgpUserException {@link PgpError#INVALID_KEY_DATA} if nothing valid precedes the error
     */
    private static void parseKeyObjects(byte[] data, List<Object> out) throws IOException, PgpUserException {
        try (InputStream in = PGPUtil.getDecoderStream(new ByteArrayInputStream(data))) {
            BcPGPObjectFactory factory = new BcPGPObjectFactory(in);
            while (true) {
                Object o;
                try {
                    o = factory.nextObject();
                } catch (IOException | RuntimeException e) {
                    if (out.isEmpty()) throw new PgpUserException(PgpError.INVALID_KEY_DATA, e);
                    break; // trailing garbage after valid keys
                }
                if (o == null) break;
                if (o instanceof PGPPublicKeyRing || o instanceof PGPSecretKeyRing) out.add(o);
            }
        } catch (IOException e) {
            throw new PgpUserException(PgpError.INVALID_KEY_DATA, e);
        }
    }

    /**
     * Loads both files into memory once.
     *
     * @throws IOException if a file is unreadable
     */
    private void load() throws IOException {
        if (publicRings != null) return;
        Map<String, PGPPublicKeyRing> pubs = new LinkedHashMap<>();
        Map<String, PGPSecretKeyRing> secs = new LinkedHashMap<>();
        for (Object o : readRingFile(publicFile)) {
            if (o instanceof PGPPublicKeyRing) {
                PGPPublicKeyRing r = (PGPPublicKeyRing) o;
                pubs.put(KeyRings.fingerprintOf(r.getPublicKey()), r);
            }
        }
        for (Object o : readRingFile(secretFile)) {
            if (o instanceof PGPSecretKeyRing) {
                PGPSecretKeyRing r = (PGPSecretKeyRing) o;
                String fp = KeyRings.fingerprintOf(r.getPublicKey());
                secs.put(fp, r);
                if (!pubs.containsKey(fp)) pubs.put(fp, KeyRings.publicRingOf(r));
            }
        }
        publicRings = pubs;
        secretRings = secs;
    }

    /**
     * @param file a keyring file
     * @return its key rings (empty if the file does not exist)
     * @throws IOException if the file is unreadable
     */
    private static List<Object> readRingFile(File file) throws IOException {
        List<Object> out = new ArrayList<>();
        if (!file.exists()) return out;
        try (InputStream in = new FileInputStream(file)) {
            BcPGPObjectFactory factory = new BcPGPObjectFactory(in);
            Object o;
            while ((o = factory.nextObject()) != null) out.add(o);
        }
        return out;
    }

    /**
     * Writes both files.
     *
     * @throws IOException if writing fails
     */
    private void save() throws IOException {
        ByteArrayOutputStream pub = new ByteArrayOutputStream();
        for (PGPPublicKeyRing r : publicRings.values()) r.encode(pub, true);
        ByteArrayOutputStream sec = new ByteArrayOutputStream();
        for (PGPSecretKeyRing r : secretRings.values()) r.encode(sec);
        writeAtomically(publicFile, pub.toByteArray());
        writeAtomically(secretFile, sec.toByteArray());
    }

    /**
     * Writes a file via a temporary file and rename, so a crash never leaves a half-written keyring.
     *
     * @param target file to replace
     * @param data   new content
     * @throws IOException if writing fails
     */
    private static void writeAtomically(File target, byte[] data) throws IOException {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(data);
            out.getFD().sync();
        }
        if (!tmp.renameTo(target)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("Could not save keyring");
        }
    }

    /**
     * @param in key data
     * @return all bytes
     * @throws IOException      on read errors
     * @throws PgpUserException {@link PgpError#IMPORT_TOO_LARGE} above 10 MiB
     */
    private static byte[] readLimited(InputStream in) throws IOException, PgpUserException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
            if (out.size() > MAX_IMPORT_BYTES) throw new PgpUserException(PgpError.IMPORT_TOO_LARGE);
        }
        return out.toByteArray();
    }
}
