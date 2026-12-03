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

import com.aztec.pgpforandroid.domain.model.KeyInfo;

import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.x9.ECNamedCurveTable;
import org.bouncycastle.bcpg.BCPGKey;
import org.bouncycastle.bcpg.ECPublicBCPGKey;
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags;
import org.bouncycastle.bcpg.sig.KeyFlags;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureList;
import org.bouncycastle.openpgp.PGPSignatureSubpacketVector;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentVerifierBuilderProvider;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Iterator;
import java.util.List;

/**
 * Determines validity and capabilities of keys: which user IDs are valid, whether the key is
 * expired or revoked, and which subkeys may be used for encryption and signing.
 *
 * <p>All self-signatures are verified cryptographically, so a tampered public key cannot smuggle
 * in e.g. an attacker's encryption subkey. Methods are synchronized because verifying a
 * {@link PGPSignature} mutates its internal state.
 */
public final class KeyAnalyzer {

    private static final int ENCRYPT_FLAGS = KeyFlags.ENCRYPT_COMMS | KeyFlags.ENCRYPT_STORAGE;
    private static final BcPGPContentVerifierBuilderProvider VERIFIER = new BcPGPContentVerifierBuilderProvider();

    /** Not instantiable. */
    private KeyAnalyzer() {
    }

    /** Result of {@link #analyze}. */
    static final class Analysis {
        /** The primary key. */
        PGPPublicKey primary;
        /** Primary (or first valid) user ID. */
        String primaryUserId;
        /** All user IDs with a valid self-certification. */
        final List<String> userIds = new ArrayList<>();
        /** Key revoked or no valid user ID. */
        boolean revoked;
        /** Expiration time or {@code null}. */
        Date expires;
        /** Valid encryption keys, newest first. */
        final List<PGPPublicKey> encryptionKeys = new ArrayList<>();
        /** Valid signing keys, newest first. */
        final List<PGPPublicKey> signingKeys = new ArrayList<>();

        /**
         * @param now reference time
         * @return {@code true} if the primary key is expired at {@code now}
         */
        boolean isExpired(Date now) {
            return expires != null && !now.before(expires);
        }

        /**
         * @param keyId a (sub)key ID
         * @return {@code true} if that key is a valid signing key
         */
        boolean canSignWith(long keyId) {
            for (PGPPublicKey k : signingKeys) if (k.getKeyID() == keyId) return true;
            return false;
        }
    }

    /**
     * Analyzes a public key ring at a given point in time.
     *
     * @param ring the key
     * @param now  reference time (e.g. now, or the time a signature was made)
     * @return the analysis
     */
    static synchronized Analysis analyze(PGPPublicKeyRing ring, Date now) {
        Analysis a = new Analysis();
        PGPPublicKey primary = ring.getPublicKey();
        a.primary = primary;

        for (Iterator<PGPSignature> it = primary.getSignaturesOfType(PGPSignature.KEY_REVOCATION); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && verifyDirect(sig, primary)) a.revoked = true;
        }

        PGPSignature directKeySig = null;
        for (Iterator<PGPSignature> it = primary.getSignaturesOfType(PGPSignature.DIRECT_KEY); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && verifyDirect(sig, primary) && newer(sig, directKeySig)) {
                directKeySig = sig;
            }
        }

        PGPSignature primaryCert = findUserIds(primary, a);
        PGPSignature selfSig = primaryCert != null ? primaryCert : directKeySig;
        long primaryValidity = keyExpirationSeconds(selfSig, directKeySig);
        if (primaryValidity > 0) {
            a.expires = new Date(primary.getCreationTime().getTime() + primaryValidity * 1000L);
        }

        if (!a.revoked && !a.isExpired(now)) {
            collectUsableKeys(ring, primary, keyFlags(selfSig, directKeySig, primary), now, a);
        }
        return a;
    }

    /**
     * Collects valid user IDs into {@code a} and determines the primary one.
     *
     * @param primary the primary key
     * @param a       analysis to fill
     * @return the self-certification of the primary user ID, or {@code null}
     */
    private static PGPSignature findUserIds(PGPPublicKey primary, Analysis a) {
        PGPSignature primaryCert = null;
        PGPSignature latestCert = null;
        for (Iterator<String> it = primary.getUserIDs(); it.hasNext(); ) {
            String uid = it.next();
            PGPSignature cert = latestValidUidCert(primary, uid);
            if (cert == null) continue;
            a.userIds.add(uid);
            boolean isPrimary = cert.getHashedSubPackets() != null && cert.getHashedSubPackets().isPrimaryUserID();
            if (isPrimary && (primaryCert == null || newer(cert, primaryCert))) {
                primaryCert = cert;
                a.primaryUserId = uid;
            }
            if (newer(cert, latestCert)) latestCert = cert;
        }
        if (a.primaryUserId == null && !a.userIds.isEmpty()) {
            a.primaryUserId = a.userIds.get(0);
            primaryCert = latestCert;
        }
        if (a.primaryUserId == null) {
            // No verifiable user ID: show the raw one, but the key is not usable.
            Iterator<String> raw = primary.getUserIDs();
            a.primaryUserId = raw.hasNext() ? raw.next() : "";
            a.revoked = true;
        }
        return primaryCert;
    }

    /**
     * Collects the valid encryption and signing keys (primary and subkeys) into {@code a}.
     *
     * @param ring         the key ring
     * @param primary      the primary key
     * @param primaryFlags key flags of the primary key
     * @param now          reference time
     * @param a            analysis to fill
     */
    private static void collectUsableKeys(PGPPublicKeyRing ring, PGPPublicKey primary, int primaryFlags,
                                          Date now, Analysis a) {
        if ((primaryFlags & ENCRYPT_FLAGS) != 0 && primary.isEncryptionKey()) a.encryptionKeys.add(primary);
        if ((primaryFlags & KeyFlags.SIGN_DATA) != 0 && canSign(primary)) a.signingKeys.add(primary);

        for (PGPPublicKey sub : ring) {
            if (sub.isMasterKey()) continue;
            PGPSignature binding = latestValidBinding(primary, sub);
            if (binding == null || isSubkeyRevoked(primary, sub)) continue;
            long validity = binding.getHashedSubPackets() != null
                    ? binding.getHashedSubPackets().getKeyExpirationTime() : 0;
            if (validity > 0 && !now.before(new Date(sub.getCreationTime().getTime() + validity * 1000L))) {
                continue;
            }
            int flags = keyFlags(binding, null, sub);
            if ((flags & ENCRYPT_FLAGS) != 0 && sub.isEncryptionKey()) a.encryptionKeys.add(sub);
            if ((flags & KeyFlags.SIGN_DATA) != 0 && canSign(sub) && hasBackSignature(binding, primary, sub)) {
                a.signingKeys.add(sub);
            }
        }
        Comparator<PGPPublicKey> newestFirst = (x, y) -> y.getCreationTime().compareTo(x.getCreationTime());
        a.encryptionKeys.sort(newestFirst);
        a.signingKeys.sort(newestFirst);
    }

    /**
     * Finds the self-certification that currently defines a user ID (used when editing a key).
     *
     * @param primary primary key
     * @param uid     user ID
     * @return newest valid, non-revoked self-certification, or {@code null}
     */
    static synchronized PGPSignature selfCertification(PGPPublicKey primary, String uid) {
        return latestValidUidCert(primary, uid);
    }

    /**
     * Finds the binding signature that currently defines a subkey (used when editing a key).
     *
     * @param primary primary key
     * @param sub     subkey
     * @return newest valid binding signature, or {@code null} if the subkey is unbound or revoked
     */
    static synchronized PGPSignature subkeyBinding(PGPPublicKey primary, PGPPublicKey sub) {
        return isSubkeyRevoked(primary, sub) ? null : latestValidBinding(primary, sub);
    }

    /**
     * Builds the UI summary of a key.
     *
     * @param ring         public key ring
     * @param secretOrNull matching secret key ring, if the private key is available
     * @param now          reference time for expiry
     * @return the summary
     */
    public static KeyInfo describe(PGPPublicKeyRing ring, PGPSecretKeyRing secretOrNull, Date now) {
        Analysis a = analyze(ring, now);
        String algorithm = algorithmName(a.primary);
        if (!a.encryptionKeys.isEmpty()) {
            String encAlg = algorithmName(a.encryptionKeys.get(0));
            if (!encAlg.equals(algorithm)) algorithm = algorithm + " / " + encAlg;
        }
        boolean canSign = secretOrNull != null && usableSigningKey(a, secretOrNull) != null;
        return new KeyInfo(KeyRings.fingerprintOf(a.primary), a.primaryUserId, a.userIds, algorithm,
                a.primary.getCreationTime(), a.expires, a.revoked, a.isExpired(now),
                secretOrNull != null, !a.encryptionKeys.isEmpty(), canSign);
    }

    /**
     * Selects the key to encrypt to.
     *
     * @param ring public key ring
     * @return the newest valid encryption (sub)key, or {@code null}
     */
    public static PGPPublicKey encryptionKey(PGPPublicKeyRing ring) {
        Analysis a = analyze(ring, new Date());
        return a.encryptionKeys.isEmpty() ? null : a.encryptionKeys.get(0);
    }

    /**
     * Selects the key to sign with.
     *
     * @param ring   public key ring
     * @param secret matching secret key ring
     * @return the newest valid signing key whose private part is available, or {@code null}
     */
    public static PGPSecretKey signingKey(PGPPublicKeyRing ring, PGPSecretKeyRing secret) {
        return usableSigningKey(analyze(ring, new Date()), secret);
    }

    /**
     * @param a      analysis of the public key
     * @param secret secret key ring
     * @return first valid signing key with private material, or {@code null}
     */
    private static PGPSecretKey usableSigningKey(Analysis a, PGPSecretKeyRing secret) {
        for (PGPPublicKey pub : a.signingKeys) {
            PGPSecretKey sk = secret.getSecretKey(pub.getKeyID());
            if (sk != null && !sk.isPrivateKeyEmpty()) return sk;
        }
        return null;
    }

    /**
     * Names a key's algorithm.
     *
     * @param key a public key
     * @return human readable algorithm, e.g. "RSA 4096", "Ed25519", "Cv25519"
     */
    public static String algorithmName(PGPPublicKey key) {
        int bits = key.getBitStrength();
        switch (key.getAlgorithm()) {
            case PublicKeyAlgorithmTags.RSA_GENERAL:
            case PublicKeyAlgorithmTags.RSA_ENCRYPT:
            case PublicKeyAlgorithmTags.RSA_SIGN:
                return "RSA " + bits;
            case PublicKeyAlgorithmTags.DSA:
                return "DSA " + bits;
            case PublicKeyAlgorithmTags.ELGAMAL_ENCRYPT:
            case PublicKeyAlgorithmTags.ELGAMAL_GENERAL:
                return "ElGamal " + bits;
            case PublicKeyAlgorithmTags.Ed25519:
                return "Ed25519";
            case PublicKeyAlgorithmTags.Ed448:
                return "Ed448";
            case PublicKeyAlgorithmTags.X25519:
                return "X25519";
            case PublicKeyAlgorithmTags.X448:
                return "X448";
            case PublicKeyAlgorithmTags.EDDSA_LEGACY:
            case PublicKeyAlgorithmTags.ECDSA:
            case PublicKeyAlgorithmTags.ECDH:
                return curveName(key);
            default:
                return "Algorithm " + key.getAlgorithm();
        }
    }

    /**
     * @param key an elliptic curve key
     * @return curve name, e.g. "Ed25519", "Cv25519" or "ECDSA P-256"
     */
    private static String curveName(PGPPublicKey key) {
        BCPGKey k = key.getPublicKeyPacket().getKey();
        if (!(k instanceof ECPublicBCPGKey)) return "EC";
        ASN1ObjectIdentifier oid = ((ECPublicBCPGKey) k).getCurveOID();
        switch (oid.getId()) {
            case "1.3.6.1.4.1.11591.15.1":
            case "1.3.101.112":
                return "Ed25519";
            case "1.3.6.1.4.1.3029.1.5.1":
            case "1.3.101.110":
                return "Cv25519";
            case "1.3.101.113":
                return "Ed448";
            case "1.3.101.111":
                return "X448";
            default:
                String name = ECNamedCurveTable.getName(oid);
                String prefix = key.getAlgorithm() == PublicKeyAlgorithmTags.ECDH ? "ECDH " : "ECDSA ";
                return prefix + (name != null ? name : oid.getId());
        }
    }

    /**
     * @param key a public key
     * @return {@code true} if its algorithm can create signatures
     */
    private static boolean canSign(PGPPublicKey key) {
        switch (key.getAlgorithm()) {
            case PublicKeyAlgorithmTags.RSA_GENERAL:
            case PublicKeyAlgorithmTags.RSA_SIGN:
            case PublicKeyAlgorithmTags.DSA:
            case PublicKeyAlgorithmTags.ECDSA:
            case PublicKeyAlgorithmTags.EDDSA_LEGACY:
            case PublicKeyAlgorithmTags.Ed25519:
            case PublicKeyAlgorithmTags.Ed448:
                return true;
            default:
                return false;
        }
    }

    /**
     * Reads the key flags; very old keys without flags get flags derived from the algorithm.
     *
     * @param sig      preferred signature
     * @param fallback second signature to look at, may be {@code null}
     * @param key      the key the flags are for
     * @return key flags bit mask
     */
    private static int keyFlags(PGPSignature sig, PGPSignature fallback, PGPPublicKey key) {
        for (PGPSignature s : new PGPSignature[]{sig, fallback}) {
            if (s == null) continue;
            PGPSignatureSubpacketVector v = s.getHashedSubPackets();
            if (v != null && v.getKeyFlags() != 0) return v.getKeyFlags();
        }
        int flags = 0;
        if (canSign(key)) flags |= KeyFlags.SIGN_DATA | KeyFlags.CERTIFY_OTHER;
        if (key.isEncryptionKey()) flags |= ENCRYPT_FLAGS;
        return flags;
    }

    /**
     * @param sig      preferred signature
     * @param fallback second signature to look at, may be {@code null}
     * @return key lifetime in seconds, 0 if unlimited
     */
    private static long keyExpirationSeconds(PGPSignature sig, PGPSignature fallback) {
        for (PGPSignature s : new PGPSignature[]{sig, fallback}) {
            if (s == null) continue;
            PGPSignatureSubpacketVector v = s.getHashedSubPackets();
            if (v != null && v.getKeyExpirationTime() > 0) return v.getKeyExpirationTime();
        }
        return 0;
    }

    /**
     * @param candidate signature to compare
     * @param current   current best, may be {@code null}
     * @return {@code true} if {@code candidate} is newer than {@code current}
     */
    private static boolean newer(PGPSignature candidate, PGPSignature current) {
        return current == null || candidate.getCreationTime().after(current.getCreationTime());
    }

    /**
     * @param sig a signature
     * @param key a key
     * @return {@code true} if the signature claims to be issued by {@code key}
     */
    private static boolean isFromKey(PGPSignature sig, PGPPublicKey key) {
        return sig.getKeyID() == key.getKeyID() || sig.getKeyID() == 0;
    }

    /**
     * @param primary primary key
     * @param uid     user ID
     * @return the newest valid, non-revoked self-certification of {@code uid}, or {@code null}
     */
    private static PGPSignature latestValidUidCert(PGPPublicKey primary, String uid) {
        PGPSignature cert = null;
        PGPSignature revocation = null;
        Iterator<PGPSignature> sigs = primary.getSignaturesForID(uid);
        if (sigs == null) return null;
        while (sigs.hasNext()) {
            PGPSignature sig = sigs.next();
            if (!isFromKey(sig, primary)) continue;
            int type = sig.getSignatureType();
            boolean isCert = type == PGPSignature.DEFAULT_CERTIFICATION || type == PGPSignature.NO_CERTIFICATION
                    || type == PGPSignature.CASUAL_CERTIFICATION || type == PGPSignature.POSITIVE_CERTIFICATION;
            if (isCert && newer(sig, cert) && verifyUid(sig, primary, uid)) {
                cert = sig;
            } else if (type == PGPSignature.CERTIFICATION_REVOCATION && newer(sig, revocation)
                    && verifyUid(sig, primary, uid)) {
                revocation = sig;
            }
        }
        if (cert != null && revocation != null && !revocation.getCreationTime().before(cert.getCreationTime())) {
            return null;
        }
        return cert;
    }

    /**
     * @param primary primary key
     * @param sub     subkey
     * @return the newest valid binding signature of {@code sub}, or {@code null}
     */
    private static PGPSignature latestValidBinding(PGPPublicKey primary, PGPPublicKey sub) {
        PGPSignature best = null;
        for (Iterator<PGPSignature> it = sub.getSignaturesOfType(PGPSignature.SUBKEY_BINDING); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && newer(sig, best) && verifyBinding(sig, primary, sub)) best = sig;
        }
        return best;
    }

    /**
     * @param primary primary key
     * @param sub     subkey
     * @return {@code true} if a valid subkey revocation exists
     */
    private static boolean isSubkeyRevoked(PGPPublicKey primary, PGPPublicKey sub) {
        for (Iterator<PGPSignature> it = sub.getSignaturesOfType(PGPSignature.SUBKEY_REVOCATION); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && verifyBinding(sig, primary, sub)) return true;
        }
        return false;
    }

    /**
     * Signing subkeys must carry an embedded "primary key binding" signature made by the subkey,
     * otherwise someone could claim another person's signing subkey as their own.
     *
     * @param binding subkey binding signature
     * @param primary primary key
     * @param sub     signing subkey
     * @return {@code true} if a valid back-signature exists
     */
    private static boolean hasBackSignature(PGPSignature binding, PGPPublicKey primary, PGPPublicKey sub) {
        List<PGPSignatureSubpacketVector> vectors = new ArrayList<>();
        if (binding.getHashedSubPackets() != null) vectors.add(binding.getHashedSubPackets());
        if (binding.getUnhashedSubPackets() != null) vectors.add(binding.getUnhashedSubPackets());
        for (PGPSignatureSubpacketVector v : vectors) {
            try {
                PGPSignatureList embedded = v.getEmbeddedSignatures();
                for (PGPSignature back : embedded) {
                    if (back.getSignatureType() != PGPSignature.PRIMARYKEY_BINDING) continue;
                    back.init(VERIFIER, sub);
                    if (back.verifyCertification(primary, sub)) return true;
                }
            } catch (Exception ignored) {
                // malformed embedded signature -> not valid
            }
        }
        return false;
    }

    /**
     * @param sig     direct-key or key revocation signature
     * @param primary primary key
     * @return {@code true} if valid
     */
    private static boolean verifyDirect(PGPSignature sig, PGPPublicKey primary) {
        try {
            sig.init(VERIFIER, primary);
            return sig.verifyCertification(primary);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * @param sig     user ID certification or revocation
     * @param primary primary key
     * @param uid     user ID
     * @return {@code true} if valid
     */
    private static boolean verifyUid(PGPSignature sig, PGPPublicKey primary, String uid) {
        try {
            sig.init(VERIFIER, primary);
            return sig.verifyCertification(uid, primary);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * @param sig     subkey binding or revocation
     * @param primary primary key
     * @param sub     subkey
     * @return {@code true} if valid
     */
    private static boolean verifyBinding(PGPSignature sig, PGPPublicKey primary, PGPPublicKey sub) {
        try {
            sig.init(VERIFIER, primary);
            return sig.verifyCertification(primary, sub);
        } catch (Exception e) {
            return false;
        }
    }
}
