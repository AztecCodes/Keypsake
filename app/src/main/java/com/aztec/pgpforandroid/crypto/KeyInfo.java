package com.aztec.pgpforandroid.crypto;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Immutable, UI-friendly summary of a key in the keyring. */
public final class KeyInfo {

    public final String fingerprint;
    public final String userId;
    public final String name;
    public final String email;
    public final List<String> userIds;
    public final String algorithm;
    public final Date created;
    /** {@code null} if the key never expires. */
    public final Date expires;
    public final boolean revoked;
    public final boolean expired;
    public final boolean hasSecret;
    public final boolean canEncrypt;
    public final boolean canSign;

    KeyInfo(String fingerprint, String userId, List<String> userIds, String algorithm, Date created,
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

    /** The 64-bit key ID (last 16 hex digits of the v4 fingerprint). */
    public String keyId() {
        return fingerprint.substring(Math.max(0, fingerprint.length() - 16));
    }

    /** Fingerprint grouped in blocks of four, e.g. {@code 1A2B 3C4D ...}. */
    public String formattedFingerprint() {
        return formatFingerprint(fingerprint);
    }

    /** A short label for pickers: "Name <email>". */
    public String label() {
        if (email.isEmpty()) return name;
        if (name.isEmpty()) return email;
        return name + " <" + email + ">";
    }

    public boolean isUsable() {
        return !revoked && !expired;
    }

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
     */
    public static String[] splitUserId(String userId) {
        if (userId == null) return new String[]{"", ""};
        String uid = userId.trim();
        int lt = uid.lastIndexOf('<');
        int gt = uid.lastIndexOf('>');
        if (lt >= 0 && gt > lt) {
            String name = uid.substring(0, lt).trim();
            String email = uid.substring(lt + 1, gt).trim();
            return new String[]{name, email};
        }
        if (uid.contains("@") && !uid.contains(" ")) {
            return new String[]{"", uid};
        }
        return new String[]{uid, ""};
    }

    /** Builds a user ID from name and email. */
    public static String buildUserId(String name, String email) {
        String n = name == null ? "" : name.trim();
        String e = email == null ? "" : email.trim();
        if (e.isEmpty()) return n;
        if (n.isEmpty()) return "<" + e + ">";
        return n + " <" + e + ">";
    }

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

    @Override
    public int hashCode() {
        return fingerprint.hashCode();
    }

    @Override
    public String toString() {
        return label() + " [" + algorithm + ", " + fingerprint.toUpperCase(Locale.ROOT) + "]";
    }
}
