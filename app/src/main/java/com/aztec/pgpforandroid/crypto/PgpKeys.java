package com.aztec.pgpforandroid.crypto;

import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.x9.ECNamedCurveTable;
import org.bouncycastle.bcpg.BCPGKey;
import org.bouncycastle.bcpg.CompressionAlgorithmTags;
import org.bouncycastle.bcpg.ECPublicBCPGKey;
import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags;
import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.bcpg.sig.Features;
import org.bouncycastle.bcpg.sig.KeyFlags;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.generators.RSAKeyPairGenerator;
import org.bouncycastle.crypto.generators.X25519KeyPairGenerator;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.RSAKeyGenerationParameters;
import org.bouncycastle.crypto.params.X25519KeyGenerationParameters;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPKeyPair;
import org.bouncycastle.openpgp.PGPKeyRingGenerator;
import org.bouncycastle.openpgp.PGPPrivateKey;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureList;
import org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator;
import org.bouncycastle.openpgp.PGPSignatureSubpacketVector;
import org.bouncycastle.openpgp.operator.PBESecretKeyEncryptor;
import org.bouncycastle.openpgp.operator.PGPDigestCalculator;
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyDecryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyEncryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentVerifierBuilderProvider;
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider;
import org.bouncycastle.openpgp.operator.bc.BcPGPKeyPair;
import org.bouncycastle.util.encoders.Hex;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Key generation and key analysis (validity, capabilities, which subkey to use).
 *
 * <p>All self-signatures are verified cryptographically before a key, user ID or subkey is
 * considered valid, so a tampered public key cannot e.g. smuggle in an attacker's encryption
 * subkey.
 */
public final class PgpKeys {

    private static final int[] PREFERRED_SYMMETRIC = {
            SymmetricKeyAlgorithmTags.AES_256, SymmetricKeyAlgorithmTags.AES_192,
            SymmetricKeyAlgorithmTags.AES_128};
    private static final int[] PREFERRED_HASH = {
            HashAlgorithmTags.SHA512, HashAlgorithmTags.SHA384, HashAlgorithmTags.SHA256,
            HashAlgorithmTags.SHA224};
    private static final int[] PREFERRED_COMPRESSION = {
            CompressionAlgorithmTags.ZLIB, CompressionAlgorithmTags.BZIP2,
            CompressionAlgorithmTags.ZIP, CompressionAlgorithmTags.UNCOMPRESSED};

    /** Encoded S2K iteration count (0xE0 = 16 MiB hashed), protects the stored secret key. */
    private static final int S2K_COUNT = 0xE0;

    private static final int ENCRYPT_FLAGS = KeyFlags.ENCRYPT_COMMS | KeyFlags.ENCRYPT_STORAGE;

    private static final BcPGPContentVerifierBuilderProvider VERIFIER =
            new BcPGPContentVerifierBuilderProvider();

    private PgpKeys() {
    }

    // ------------------------------------------------------------------------------------------
    // Generation
    // ------------------------------------------------------------------------------------------

    /**
     * Generates a new key: a certification+signing primary key and an encryption subkey.
     *
     * @param validitySeconds key lifetime in seconds, 0 for a key that never expires
     */
    public static PGPSecretKeyRing generate(String userId, char[] passphrase, KeyType type,
                                            long validitySeconds) throws PGPException {
        SecureRandom random = new SecureRandom();
        // OpenPGP timestamps have second precision.
        Date now = new Date((System.currentTimeMillis() / 1000L) * 1000L);

        PGPKeyPair primary;
        PGPKeyPair encryption;
        if (type == KeyType.ED25519) {
            Ed25519KeyPairGenerator ed = new Ed25519KeyPairGenerator();
            ed.init(new Ed25519KeyGenerationParameters(random));
            primary = new BcPGPKeyPair(PublicKeyPacket.VERSION_4,
                    PublicKeyAlgorithmTags.EDDSA_LEGACY, ed.generateKeyPair(), now);

            X25519KeyPairGenerator x = new X25519KeyPairGenerator();
            x.init(new X25519KeyGenerationParameters(random));
            encryption = new BcPGPKeyPair(PublicKeyPacket.VERSION_4,
                    PublicKeyAlgorithmTags.ECDH, x.generateKeyPair(), now);
        } else {
            primary = new BcPGPKeyPair(PublicKeyPacket.VERSION_4,
                    PublicKeyAlgorithmTags.RSA_GENERAL, rsa(type.rsaBits(), random), now);
            encryption = new BcPGPKeyPair(PublicKeyPacket.VERSION_4,
                    PublicKeyAlgorithmTags.RSA_GENERAL, rsa(type.rsaBits(), random), now);
        }

        PGPSignatureSubpacketGenerator primaryAttrs = new PGPSignatureSubpacketGenerator();
        primaryAttrs.setKeyFlags(true, KeyFlags.CERTIFY_OTHER | KeyFlags.SIGN_DATA);
        primaryAttrs.setPreferredSymmetricAlgorithms(false, PREFERRED_SYMMETRIC);
        primaryAttrs.setPreferredHashAlgorithms(false, PREFERRED_HASH);
        primaryAttrs.setPreferredCompressionAlgorithms(false, PREFERRED_COMPRESSION);
        primaryAttrs.setFeature(false, Features.FEATURE_MODIFICATION_DETECTION);
        primaryAttrs.setPrimaryUserID(false, true);
        if (validitySeconds > 0) primaryAttrs.setKeyExpirationTime(false, validitySeconds);

        PGPSignatureSubpacketGenerator subAttrs = new PGPSignatureSubpacketGenerator();
        subAttrs.setKeyFlags(true, ENCRYPT_FLAGS);
        if (validitySeconds > 0) subAttrs.setKeyExpirationTime(false, validitySeconds);

        BcPGPDigestCalculatorProvider digests = new BcPGPDigestCalculatorProvider();
        PGPDigestCalculator sha1 = digests.get(HashAlgorithmTags.SHA1);
        PBESecretKeyEncryptor protector = new BcPBESecretKeyEncryptorBuilder(
                SymmetricKeyAlgorithmTags.AES_256, digests.get(HashAlgorithmTags.SHA256), S2K_COUNT)
                .setSecureRandom(random)
                .build(passphrase);

        PGPKeyRingGenerator generator = new PGPKeyRingGenerator(
                PGPSignature.POSITIVE_CERTIFICATION, primary, userId, sha1,
                primaryAttrs.generate(), null,
                new BcPGPContentSignerBuilder(primary.getPublicKey().getAlgorithm(),
                        HashAlgorithmTags.SHA512),
                protector);
        generator.addSubKey(encryption, subAttrs.generate(), null);
        return generator.generateSecretKeyRing();
    }

    private static AsymmetricCipherKeyPair rsa(int bits, SecureRandom random) {
        RSAKeyPairGenerator gen = new RSAKeyPairGenerator();
        gen.init(new RSAKeyGenerationParameters(BigInteger.valueOf(0x10001), random, bits, 80));
        return gen.generateKeyPair();
    }

    // ------------------------------------------------------------------------------------------
    // Secret key handling
    // ------------------------------------------------------------------------------------------

    /** Decrypts a secret key with its passphrase. */
    public static PGPPrivateKey unlock(PGPSecretKey key, char[] passphrase) throws PgpUserException {
        if (key.isPrivateKeyEmpty()) {
            throw new PgpUserException("The private part of this key is not stored on this device.");
        }
        try {
            PGPPrivateKey priv = key.extractPrivateKey(
                    new BcPBESecretKeyDecryptorBuilder(new BcPGPDigestCalculatorProvider())
                            .build(passphrase));
            if (priv == null) throw new PgpUserException.WrongPassphrase();
            return priv;
        } catch (PGPException | IllegalArgumentException e) {
            throw new PgpUserException.WrongPassphrase();
        }
    }

    /** Extracts the public keys contained in a secret key ring. */
    public static PGPPublicKeyRing publicRingOf(PGPSecretKeyRing secret) {
        List<PGPPublicKey> keys = new ArrayList<>();
        for (Iterator<PGPPublicKey> it = secret.getPublicKeys(); it.hasNext(); ) {
            keys.add(it.next());
        }
        return new PGPPublicKeyRing(keys);
    }

    /**
     * Copy of the ring without third-party certifications, i.e. only what is needed to use the
     * key. Keeps QR codes as small as possible.
     */
    public static PGPPublicKeyRing stripThirdPartySignatures(PGPPublicKeyRing ring) {
        PGPPublicKey primary = ring.getPublicKey();
        long primaryId = primary.getKeyID();
        List<PGPPublicKey> out = new ArrayList<>();
        for (PGPPublicKey key : ring) {
            PGPPublicKey copy = key;
            for (Iterator<PGPSignature> it = key.getSignatures(); it.hasNext(); ) {
                PGPSignature sig = it.next();
                if (sig.getKeyID() != primaryId && sig.getKeyID() != key.getKeyID()) {
                    copy = PGPPublicKey.removeCertification(copy, sig);
                    if (copy == null) copy = key; // should not happen, keep original
                }
            }
            out.add(copy);
        }
        return new PGPPublicKeyRing(out);
    }

    // ------------------------------------------------------------------------------------------
    // Analysis
    // ------------------------------------------------------------------------------------------

    /** Result of {@link #analyze}. */
    static final class Analysis {
        PGPPublicKey primary;
        String primaryUserId;
        final List<String> userIds = new ArrayList<>();
        boolean revoked;
        Date expires;
        /** Valid encryption keys, newest first. */
        final List<PGPPublicKey> encryptionKeys = new ArrayList<>();
        /** Valid signing keys, newest first. */
        final List<PGPPublicKey> signingKeys = new ArrayList<>();

        boolean isExpired(Date now) {
            return expires != null && !now.before(expires);
        }
    }

    /** Analyzes a public key ring. Synchronized because signature verification mutates state. */
    static synchronized Analysis analyze(PGPPublicKeyRing ring, Date now) {
        Analysis a = new Analysis();
        PGPPublicKey primary = ring.getPublicKey();
        a.primary = primary;

        // Key revocation
        for (Iterator<PGPSignature> it = primary.getSignaturesOfType(PGPSignature.KEY_REVOCATION); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && verifyDirect(sig, primary)) {
                a.revoked = true;
            }
        }

        // Direct key signature (may carry flags/expiration)
        PGPSignature directKeySig = null;
        for (Iterator<PGPSignature> it = primary.getSignaturesOfType(PGPSignature.DIRECT_KEY); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && verifyDirect(sig, primary) && newer(sig, directKeySig)) {
                directKeySig = sig;
            }
        }

        // User IDs and their self-certifications
        PGPSignature primaryCert = null;
        PGPSignature latestCert = null;
        for (Iterator<String> it = primary.getUserIDs(); it.hasNext(); ) {
            String uid = it.next();
            PGPSignature cert = latestValidUidCert(primary, uid);
            if (cert == null) continue;
            a.userIds.add(uid);
            boolean isPrimary = cert.getHashedSubPackets() != null
                    && cert.getHashedSubPackets().isPrimaryUserID();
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

        PGPSignature selfSig = primaryCert != null ? primaryCert : directKeySig;
        long primaryValidity = keyExpirationSeconds(selfSig, directKeySig);
        if (primaryValidity > 0) {
            a.expires = new Date(primary.getCreationTime().getTime() + primaryValidity * 1000L);
        }
        boolean primaryOk = !a.revoked && !a.isExpired(now);
        int primaryFlags = keyFlags(selfSig, directKeySig, primary);

        List<PGPPublicKey> enc = new ArrayList<>();
        List<PGPPublicKey> sign = new ArrayList<>();
        if (primaryOk) {
            if ((primaryFlags & ENCRYPT_FLAGS) != 0 && primary.isEncryptionKey()) enc.add(primary);
            if ((primaryFlags & KeyFlags.SIGN_DATA) != 0 && canSign(primary)) sign.add(primary);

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
                if ((flags & ENCRYPT_FLAGS) != 0 && sub.isEncryptionKey()) enc.add(sub);
                if ((flags & KeyFlags.SIGN_DATA) != 0 && canSign(sub) && hasBackSignature(binding, primary, sub)) {
                    sign.add(sub);
                }
            }
        }
        Comparator<PGPPublicKey> newestFirst =
                (x, y) -> y.getCreationTime().compareTo(x.getCreationTime());
        enc.sort(newestFirst);
        sign.sort(newestFirst);
        a.encryptionKeys.addAll(enc);
        a.signingKeys.addAll(sign);
        return a;
    }

    /** Builds the UI summary for a key. */
    public static KeyInfo describe(PGPPublicKeyRing ring, PGPSecretKeyRing secretOrNull, Date now) {
        Analysis a = analyze(ring, now);
        String fingerprint = Hex.toHexString(a.primary.getFingerprint()).toUpperCase(Locale.ROOT);
        String algorithm = algorithmName(a.primary);
        if (!a.encryptionKeys.isEmpty()) {
            String encAlg = algorithmName(a.encryptionKeys.get(0));
            if (!encAlg.equals(algorithm)) algorithm = algorithm + " / " + encAlg;
        }
        boolean canSign = secretOrNull != null && usableSigningKey(a, secretOrNull) != null;
        return new KeyInfo(fingerprint, a.primaryUserId, a.userIds, algorithm,
                a.primary.getCreationTime(), a.expires, a.revoked, a.isExpired(now),
                secretOrNull != null, !a.encryptionKeys.isEmpty(), canSign);
    }

    /** Newest valid encryption (sub)key of a ring, or {@code null}. */
    public static PGPPublicKey encryptionKey(PGPPublicKeyRing ring) {
        Analysis a = analyze(ring, new Date());
        return a.encryptionKeys.isEmpty() ? null : a.encryptionKeys.get(0);
    }

    /** The newest valid signing key that has private key material available. */
    public static PGPSecretKey signingKey(PGPPublicKeyRing ring, PGPSecretKeyRing secret) {
        return usableSigningKey(analyze(ring, new Date()), secret);
    }

    private static PGPSecretKey usableSigningKey(Analysis a, PGPSecretKeyRing secret) {
        for (PGPPublicKey pub : a.signingKeys) {
            PGPSecretKey sk = secret.getSecretKey(pub.getKeyID());
            if (sk != null && !sk.isPrivateKeyEmpty()) return sk;
        }
        return null;
    }

    /** Human readable algorithm, e.g. "RSA 4096", "Ed25519", "Cv25519". */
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

    private static String curveName(PGPPublicKey key) {
        BCPGKey k = key.getPublicKeyPacket().getKey();
        if (k instanceof ECPublicBCPGKey) {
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
        return "EC";
    }

    // ------------------------------------------------------------------------------------------
    // Signature helpers
    // ------------------------------------------------------------------------------------------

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

    private static int keyFlags(PGPSignature sig, PGPSignature fallback, PGPPublicKey key) {
        for (PGPSignature s : new PGPSignature[]{sig, fallback}) {
            if (s == null) continue;
            PGPSignatureSubpacketVector v = s.getHashedSubPackets();
            if (v != null && v.getKeyFlags() != 0) return v.getKeyFlags();
        }
        // Very old keys without key flags: derive from the algorithm.
        int flags = 0;
        if (canSign(key)) flags |= KeyFlags.SIGN_DATA | KeyFlags.CERTIFY_OTHER;
        if (key.isEncryptionKey()) flags |= ENCRYPT_FLAGS;
        return flags;
    }

    private static long keyExpirationSeconds(PGPSignature sig, PGPSignature fallback) {
        for (PGPSignature s : new PGPSignature[]{sig, fallback}) {
            if (s == null) continue;
            PGPSignatureSubpacketVector v = s.getHashedSubPackets();
            if (v != null && v.getKeyExpirationTime() > 0) return v.getKeyExpirationTime();
        }
        return 0;
    }

    private static boolean newer(PGPSignature candidate, PGPSignature current) {
        return current == null || candidate.getCreationTime().after(current.getCreationTime());
    }

    private static boolean isFromKey(PGPSignature sig, PGPPublicKey key) {
        return sig.getKeyID() == key.getKeyID() || sig.getKeyID() == 0;
    }

    private static PGPSignature latestValidUidCert(PGPPublicKey primary, String uid) {
        PGPSignature cert = null;
        PGPSignature revocation = null;
        Iterator<PGPSignature> sigs = primary.getSignaturesForID(uid);
        if (sigs == null) return null;
        while (sigs.hasNext()) {
            PGPSignature sig = sigs.next();
            if (!isFromKey(sig, primary)) continue;
            int type = sig.getSignatureType();
            boolean isCert = type == PGPSignature.DEFAULT_CERTIFICATION
                    || type == PGPSignature.NO_CERTIFICATION
                    || type == PGPSignature.CASUAL_CERTIFICATION
                    || type == PGPSignature.POSITIVE_CERTIFICATION;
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

    private static PGPSignature latestValidBinding(PGPPublicKey primary, PGPPublicKey sub) {
        PGPSignature best = null;
        for (Iterator<PGPSignature> it = sub.getSignaturesOfType(PGPSignature.SUBKEY_BINDING); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && newer(sig, best) && verifyBinding(sig, primary, sub)) {
                best = sig;
            }
        }
        return best;
    }

    private static boolean isSubkeyRevoked(PGPPublicKey primary, PGPPublicKey sub) {
        for (Iterator<PGPSignature> it = sub.getSignaturesOfType(PGPSignature.SUBKEY_REVOCATION); it.hasNext(); ) {
            PGPSignature sig = it.next();
            if (isFromKey(sig, primary) && verifyBinding(sig, primary, sub)) return true;
        }
        return false;
    }

    /** Signing subkeys must carry an embedded "primary key binding" signature made by the subkey. */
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

    private static boolean verifyDirect(PGPSignature sig, PGPPublicKey primary) {
        try {
            sig.init(VERIFIER, primary);
            return sig.verifyCertification(primary);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean verifyUid(PGPSignature sig, PGPPublicKey primary, String uid) {
        try {
            sig.init(VERIFIER, primary);
            return sig.verifyCertification(uid, primary);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean verifyBinding(PGPSignature sig, PGPPublicKey primary, PGPPublicKey sub) {
        try {
            sig.init(VERIFIER, primary);
            return sig.verifyCertification(primary, sub);
        } catch (Exception e) {
            return false;
        }
    }
}
