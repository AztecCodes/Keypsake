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
package com.aztec.pgpforandroid.domain.model;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/** Immutable, UI-friendly summary of a key in the keyring. */
public final class KeyInfo {

    /** Upper-case hex fingerprint of the primary key; identifies the key everywhere in the app. */
    public final String fingerprint;
    /** The primary user ID, e.g. {@code "Jane Doe <jane@example.org>"}. */
    public final String userId;
    /** Name part of {@link #userId}, may be empty. */
    public final String name;
    /** Email part of {@link #userId}, may be empty. */
    public final String email;
    /** All valid user IDs. */
    public final List<String> userIds;
    /** Human readable algorithm, e.g. "Ed25519 / Cv25519" or "RSA 4096". */
    public final String algorithm;
    /** Creation time of the primary key. */
    public final Date created;
    /** Expiration time, {@code null} if the key never expires. */
    public final Date expires;
    /** The key was revoked by its owner (or has no valid user ID). */
    public final boolean revoked;
    /** The key is expired. */
    public final boolean expired;
    /** The private key is available on this device. */
    public final boolean hasSecret;
    /** The key has a valid encryption (sub)key. */
    public final boolean canEncrypt;
    /** The key has a valid signing (sub)key whose private part is available. */
    public final boolean canSign;

    /**
     * Creates a key summary; normally done by {@code KeyAnalyzer.describe}.
     *
     * @param fingerprint primary key fingerprint (hex)
     * @param userId      primary user ID
     * @param userIds     all valid user IDs
     * @param algorithm   human readable algorithm
     * @param created     creation time
     * @param expires     expiration time or {@code null}
     * @param revoked     revoked flag
     * @param expired     expired flag
     * @param hasSecret   private key available
     * @param canEncrypt  usable for encryption
     * @param canSign     usable for signing
     */
    public KeyInfo(String fingerprint, String userId, List<String> userIds, String algorithm, Date created,
                   Date expires, boolean revoked, boolean expired, boolean hasSecret, boolean canEncrypt,
                   boolean canSign) {
        this.fingerprint = fingerprint;
        this.userId = userId;
        String[] parts = splitUserId(userId);
        this.name = parts[0];
        this.email = parts[1];
        this.userIds = Collections.unmodifiableList(userIds);
        this.algorithm = algorithm;
        this.created = created;
        this.expires = expires;
        this.revoked = revoked;
        this.expired = expired;
        this.hasSecret = hasSecret;
        this.canEncrypt = canEncrypt;
        this.canSign = canSign;
    }

    /**
     * Returns the 64-bit key ID (last 16 hex digits of the v4 fingerprint).
     *
     * @return the 64-bit key ID (last 16 hex digits of the v4 fingerprint)
     */
    public String keyId() {
        return fingerprint.substring(Math.max(0, fingerprint.length() - 16));
    }

    /**
     * Returns the fingerprint grouped in blocks of four, e.g. {@code 1A2B 3C4D ...}.
     *
     * @return the fingerprint grouped in blocks of four, e.g. {@code 1A2B 3C4D ...}
     */
    public String formattedFingerprint() {
        return formatFingerprint(fingerprint);
    }

    /**
     * Returns "Name &lt;email&gt;", or whichever of the two is present.
     *
     * @return "Name &lt;email&gt;", or whichever of the two is present
     */
    public String label() {
        if (email.isEmpty()) return name;
        if (name.isEmpty()) return email;
        return name + " <" + email + ">";
    }

    /**
     * Returns {@code true} if the key is neither revoked nor expired.
     *
     * @return {@code true} if the key is neither revoked nor expired
     */
    public boolean isUsable() {
        return !revoked && !expired;
    }

    /**
     * Groups a hex string in blocks of four characters with a wider gap in the middle.
     *
     * @param hex fingerprint or key ID
     * @return the formatted string
     */
    public static String formatFingerprint(String hex) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hex.length(); i += 4) {
            if (i > 0) sb.append(i == hex.length() / 2 ? "  " : " ");
            sb.append(hex, i, Math.min(hex.length(), i + 4));
        }
        return sb.toString();
    }

    /**
     * Splits a user ID like {@code "Jane Doe (work) <jane@example.com>"} into name and email.
     * Never throws, also for user IDs without an email address.
     *
     * @param userId the user ID, may be {@code null}
     * @return a two-element array {@code {name, email}}, elements may be empty
     */
    public static String[] splitUserId(String userId) {
        if (userId == null) return new String[]{"", ""};
        String uid = userId.trim();
        int lt = uid.lastIndexOf('<');
        int gt = uid.lastIndexOf('>');
        if (lt >= 0 && gt > lt) {
            return new String[]{uid.substring(0, lt).trim(), uid.substring(lt + 1, gt).trim()};
        }
        if (uid.contains("@") && !uid.contains(" ")) {
            return new String[]{"", uid};
        }
        return new String[]{uid, ""};
    }

    /**
     * Builds a user ID from name and email.
     *
     * @param name  name, may be empty
     * @param email email, may be empty
     * @return e.g. {@code "Jane <jane@example.org>"}
     */
    public static String buildUserId(String name, String email) {
        String n = name == null ? "" : name.trim();
        String e = email == null ? "" : email.trim();
        if (e.isEmpty()) return n;
        if (n.isEmpty()) return "<" + e + ">";
        return n + " <" + e + ">";
    }

    /**
     * Value equality over all displayed properties (used by list diffing).
     *
     * @param o other object
     * @return {@code true} if both describe the same key in the same state
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof KeyInfo)) return false;
        KeyInfo k = (KeyInfo) o;
        return revoked == k.revoked && expired == k.expired && hasSecret == k.hasSecret
                && canEncrypt == k.canEncrypt && canSign == k.canSign
                && fingerprint.equals(k.fingerprint) && userId.equals(k.userId)
                && userIds.equals(k.userIds) && algorithm.equals(k.algorithm)
                && Objects.equals(expires, k.expires);
    }

    /**
     * @return hash of the fingerprint
     */
    @Override
    public int hashCode() {
        return fingerprint.hashCode();
    }

    /**
     * @return debug representation
     */
    @Override
    public String toString() {
        return label() + " [" + algorithm + ", " + fingerprint + "]";
    }
}
