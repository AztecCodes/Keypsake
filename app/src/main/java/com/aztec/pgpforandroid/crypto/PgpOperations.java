package com.aztec.pgpforandroid.crypto;

import org.bouncycastle.bcpg.ArmoredOutputStream;
import org.bouncycastle.bcpg.CompressionAlgorithmTags;
import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.openpgp.PGPCompressedData;
import org.bouncycastle.openpgp.PGPCompressedDataGenerator;
import org.bouncycastle.openpgp.PGPEncryptedData;
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator;
import org.bouncycastle.openpgp.PGPEncryptedDataList;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPLiteralData;
import org.bouncycastle.openpgp.PGPLiteralDataGenerator;
import org.bouncycastle.openpgp.PGPMarker;
import org.bouncycastle.openpgp.PGPOnePassSignature;
import org.bouncycastle.openpgp.PGPOnePassSignatureList;
import org.bouncycastle.openpgp.PGPPrivateKey;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyEncryptedData;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureGenerator;
import org.bouncycastle.openpgp.PGPSignatureList;
import org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentVerifierBuilderProvider;
import org.bouncycastle.openpgp.operator.bc.BcPGPDataEncryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyDataDecryptorFactory;
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyKeyEncryptionMethodGenerator;
import org.bouncycastle.util.io.Streams;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Encryption, decryption, signing and verification using the keys in a {@link KeyRepository}.
 *
 * <p>Everything is streamed, so files of any size can be processed without loading them into
 * memory. Messages are always encrypted with AES-256 and an integrity check (MDC); messages
 * without integrity protection are refused when decrypting.
 */
public final class PgpOperations {

    private static final int BUFFER = 64 * 1024;
    private static final String BEGIN_SIGNED = "-----BEGIN PGP SIGNED MESSAGE-----";
    private static final String BEGIN_SIGNATURE = "-----BEGIN PGP SIGNATURE-----";
    private static final String END_SIGNATURE = "-----END PGP SIGNATURE-----";
    private static final String BEGIN_MESSAGE = "-----BEGIN PGP MESSAGE-----";

    private final KeyRepository repo;
    private final BcPGPContentVerifierBuilderProvider verifier = new BcPGPContentVerifierBuilderProvider();
    private final SecureRandom random = new SecureRandom();

    public PgpOperations(KeyRepository repo) {
        this.repo = repo;
    }

    /** A signing key that has been unlocked with its passphrase. */
    public static final class Signer {
        final PGPPrivateKey privateKey;
        final PGPPublicKey publicKey;
        final String fingerprint;

        Signer(PGPPrivateKey privateKey, PGPPublicKey publicKey, String fingerprint) {
            this.privateKey = privateKey;
            this.publicKey = publicKey;
            this.fingerprint = fingerprint;
        }
    }

    /** Decrypted or verified text plus signature status. */
    public static final class TextResult {
        public final SignatureResult signature;
        public final String text;

        TextResult(SignatureResult signature, String text) {
            this.signature = signature;
            this.text = text;
        }
    }

    // ------------------------------------------------------------------------------------------
    // Keys
    // ------------------------------------------------------------------------------------------

    /** Unlocks the signing (sub)key of a key pair. */
    public Signer unlockSigner(String fingerprint, char[] passphrase) throws IOException, PgpUserException {
        PGPPublicKeyRing pub = repo.publicRing(fingerprint);
        PGPSecretKeyRing sec = repo.secretRing(fingerprint);
        PGPSecretKey sk = PgpKeys.signingKey(pub, sec);
        if (sk == null) throw new PgpUserException("This key can't be used for signing (expired, revoked or no signing key)");
        PGPPublicKey pk = pub.getPublicKey(sk.getKeyID());
        return new Signer(PgpKeys.unlock(sk, passphrase), pk != null ? pk : sk.getPublicKey(),
                KeyRepository.fingerprintOf(pub.getPublicKey()));
    }

    /** Checks a passphrase for the key used to decrypt, without decrypting anything. */
    public void checkPassphrase(String fingerprint, char[] passphrase) throws IOException, PgpUserException {
        PGPSecretKeyRing sec = repo.secretRing(fingerprint);
        PGPSecretKey candidate = null;
        for (PGPSecretKey k : sec) {
            if (!k.isPrivateKeyEmpty()) {
                candidate = k;
                break;
            }
        }
        if (candidate == null) throw new PgpUserException("The private part of this key is not stored on this device.");
        PgpKeys.unlock(candidate, passphrase);
    }

    // ------------------------------------------------------------------------------------------
    // Encryption
    // ------------------------------------------------------------------------------------------

    /**
     * Encrypts (and optionally signs) data.
     *
     * @param recipients fingerprints of the recipients' keys
     * @param signer     optional; the signer's own key is added as a recipient so the sender can
     *                   still read the message later
     * @param armor      ASCII armored output (text) instead of binary
     * @param textMode   data is UTF-8 text (affects literal data format and compression)
     */
    public void encrypt(InputStream in, OutputStream out, List<String> recipients, Signer signer,
                        boolean armor, boolean textMode, String fileName)
            throws IOException, PgpUserException {
        Map<Long, PGPPublicKey> keys = new LinkedHashMap<>();
        for (String fp : recipients) {
            PGPPublicKeyRing ring = repo.publicRing(fp);
            PGPPublicKey k = PgpKeys.encryptionKey(ring);
            if (k == null) {
                KeyInfo info = repo.info(fp);
                throw new PgpUserException("The key of " + info.label()
                        + " can't be used for encryption (expired, revoked or no encryption key).");
            }
            keys.put(k.getKeyID(), k);
        }
        if (signer != null) {
            PGPPublicKey self = PgpKeys.encryptionKey(repo.publicRing(signer.fingerprint));
            if (self != null) keys.put(self.getKeyID(), self);
        }
        if (keys.isEmpty()) throw new PgpUserException("Choose a recipient");

        OutputStream target = armor ? armored(out) : nonClosing(out);
        try {
            PGPEncryptedDataGenerator encGen = new PGPEncryptedDataGenerator(
                    new BcPGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256)
                            .setWithIntegrityPacket(true)
                            .setSecureRandom(random));
            for (PGPPublicKey k : keys.values()) {
                encGen.addMethod(new BcPublicKeyKeyEncryptionMethodGenerator(k).setSecureRandom(random));
            }
            OutputStream encOut = encGen.open(target, new byte[BUFFER]);
            PGPCompressedDataGenerator compGen = null;
            OutputStream payload = encOut;
            if (textMode) {
                compGen = new PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB);
                payload = compGen.open(encOut);
            }
            writeLiteral(in, payload, signer, textMode, fileName);
            if (compGen != null) compGen.close();
            encGen.close();
        } catch (PGPException e) {
            throw new PgpUserException("Encryption failed: " + e.getMessage(), e);
        } finally {
            target.close();
        }
    }

    /** Convenience wrapper: encrypts text to an ASCII armored message. */
    public String encryptText(String text, List<String> recipients, Signer signer)
            throws IOException, PgpUserException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        encrypt(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), out, recipients,
                signer, true, true, "");
        return out.toString(StandardCharsets.US_ASCII.name());
    }

    private void writeLiteral(InputStream in, OutputStream out, Signer signer, boolean textMode,
                              String fileName) throws IOException, PGPException {
        PGPSignatureGenerator sigGen = null;
        if (signer != null) {
            sigGen = signatureGenerator(signer, PGPSignature.BINARY_DOCUMENT);
            sigGen.generateOnePassVersion(false).encode(out);
        }
        PGPLiteralDataGenerator litGen = new PGPLiteralDataGenerator();
        OutputStream lit = litGen.open(out, textMode ? PGPLiteralData.UTF8 : PGPLiteralData.BINARY,
                fileName == null ? "" : fileName, new Date(), new byte[BUFFER]);
        byte[] buf = new byte[BUFFER];
        int n;
        while ((n = in.read(buf)) != -1) {
            lit.write(buf, 0, n);
            if (sigGen != null) sigGen.update(buf, 0, n);
        }
        litGen.close();
        if (sigGen != null) sigGen.generate().encode(out);
    }

    private PGPSignatureGenerator signatureGenerator(Signer signer, int type) throws PGPException {
        PGPSignatureGenerator gen = new PGPSignatureGenerator(
                new BcPGPContentSignerBuilder(signer.publicKey.getAlgorithm(), HashAlgorithmTags.SHA512)
                        .setSecureRandom(random),
                signer.publicKey);
        gen.init(type, signer.privateKey);
        PGPSignatureSubpacketGenerator attrs = new PGPSignatureSubpacketGenerator();
        attrs.setSignatureCreationTime(false, new Date());
        attrs.setIssuerFingerprint(false, signer.publicKey);
        gen.setHashedSubpackets(attrs.generate());
        return gen;
    }

    // ------------------------------------------------------------------------------------------
    // Decryption
    // ------------------------------------------------------------------------------------------

    /**
     * Finds the key pair that can decrypt a message, so the UI can ask for the right passphrase.
     *
     * @return fingerprint of the (primary) key to unlock
     * @throws PgpUserException if the data is not an encrypted message or no key matches
     */
    public String findDecryptionKey(InputStream in) throws IOException, PgpUserException {
        PGPEncryptedDataList list = readEncryptedDataList(in);
        Match m = match(list);
        return KeyRepository.fingerprintOf(m.ring.getPublicKey());
    }

    /** Decrypts a message, verifying its signature if it carries one. */
    public DecryptionResult decrypt(InputStream in, OutputStream out, char[] passphrase)
            throws IOException, PgpUserException {
        PGPEncryptedDataList list = readEncryptedDataList(in);
        Match m = match(list);
        PGPPrivateKey privateKey = PgpKeys.unlock(m.secretKey, passphrase);
        try {
            InputStream clear = m.data.getDataStream(new BcPublicKeyDataDecryptorFactory(privateKey));
            if (!m.data.isIntegrityProtected() && !m.data.isAEAD()) {
                throw new PgpUserException("Refusing to decrypt: the message has no integrity "
                        + "protection, so it could have been tampered with.");
            }
            DecryptionResult result = readMessage(new BcPGPObjectFactory(clear), out);
            Streams.drain(clear);
            if (!m.data.isAEAD() && !m.data.verify()) {
                throw new PgpUserException("Integrity check failed: the message was modified or is corrupted.");
            }
            return result;
        } catch (PGPException e) {
            throw new PgpUserException("Decryption failed: " + e.getMessage(), e);
        }
    }

    /** Convenience wrapper for armored text messages. */
    public TextResult decryptText(String armored, char[] passphrase) throws IOException, PgpUserException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DecryptionResult r = decrypt(textStream(armored, BEGIN_MESSAGE), out, passphrase);
        return new TextResult(r.signature, out.toString(StandardCharsets.UTF_8.name()));
    }

    /** Finds the key pair needed to decrypt a pasted text message. */
    public String findDecryptionKey(String armored) throws IOException, PgpUserException {
        return findDecryptionKey(textStream(armored, BEGIN_MESSAGE));
    }

    /** Wraps a pasted text message so leading text before the armor header is ignored. */
    public static InputStream textStream(String text, String header) {
        String t = text.trim();
        int idx = t.indexOf(header);
        if (idx > 0) t = t.substring(idx);
        return new ByteArrayInputStream(t.getBytes(StandardCharsets.UTF_8));
    }

    private static final class Match {
        PGPPublicKeyEncryptedData data;
        PGPSecretKey secretKey;
        PGPSecretKeyRing ring;
    }

    private Match match(PGPEncryptedDataList list) throws IOException, PgpUserException {
        List<String> ids = new ArrayList<>();
        boolean passwordOnly = true;
        for (PGPEncryptedData ed : list) {
            if (!(ed instanceof PGPPublicKeyEncryptedData)) continue;
            passwordOnly = false;
            PGPPublicKeyEncryptedData pk = (PGPPublicKeyEncryptedData) ed;
            long id = pk.getKeyID();
            ids.add(String.format(Locale.ROOT, "%016X", id));
            PGPSecretKeyRing ring = repo.secretRingForKeyId(id);
            if (ring == null) continue;
            PGPSecretKey sk = ring.getSecretKey(id);
            if (sk == null || sk.isPrivateKeyEmpty()) continue;
            Match m = new Match();
            m.data = pk;
            m.secretKey = sk;
            m.ring = ring;
            return m;
        }
        if (passwordOnly) {
            throw new PgpUserException("This message is encrypted with a password, which is not supported.");
        }
        throw new PgpUserException("None of your private keys can decrypt this. It is encrypted for key ID(s): "
                + String.join(", ", ids));
    }

    private PGPEncryptedDataList readEncryptedDataList(InputStream raw) throws IOException, PgpUserException {
        Object o;
        try {
            BcPGPObjectFactory factory = new BcPGPObjectFactory(PGPUtil.getDecoderStream(raw));
            o = factory.nextObject();
            while (o instanceof PGPMarker) o = factory.nextObject();
        } catch (IOException | RuntimeException e) {
            throw new PgpUserException("This is not a valid OpenPGP message", e);
        }
        if (o instanceof PGPEncryptedDataList) return (PGPEncryptedDataList) o;
        if (o instanceof PGPCompressedData || o instanceof PGPOnePassSignatureList
                || o instanceof PGPLiteralData || o instanceof PGPSignatureList) {
            throw new PgpUserException("This message is not encrypted (it may only be signed). Use Verify instead.");
        }
        throw new PgpUserException("This is not an encrypted OpenPGP message");
    }

    /**
     * Reads the inner layers of a message (compression, one-pass signatures, literal data,
     * signatures), writes the content to {@code out} and verifies the signature.
     */
    private DecryptionResult readMessage(BcPGPObjectFactory factory, OutputStream out)
            throws IOException, PgpUserException, PGPException {
        PGPOnePassSignature ops = null;
        PGPSignature prefixSig = null;
        PGPPublicKeyRing signerRing = null;
        long signerKeyId = 0;
        boolean signed = false;
        boolean literalSeen = false;
        String fileName = null;
        SignatureResult signature = null;

        Object o = nextObject(factory);
        while (o != null) {
            if (o instanceof PGPCompressedData) {
                factory = new BcPGPObjectFactory(((PGPCompressedData) o).getDataStream());
            } else if (o instanceof PGPOnePassSignatureList) {
                signed = true;
                PGPOnePassSignatureList list = (PGPOnePassSignatureList) o;
                for (int i = 0; i < list.size() && ops == null; i++) {
                    PGPOnePassSignature candidate = list.get(i);
                    if (signerKeyId == 0) signerKeyId = candidate.getKeyID();
                    PGPPublicKeyRing ring = repo.publicRingForKeyId(candidate.getKeyID());
                    if (ring != null) {
                        candidate.init(verifier, ring.getPublicKey(candidate.getKeyID()));
                        ops = candidate;
                        signerRing = ring;
                        signerKeyId = candidate.getKeyID();
                    }
                }
            } else if (o instanceof PGPSignatureList) {
                PGPSignatureList list = (PGPSignatureList) o;
                if (!literalSeen) {
                    // Old style: signature packets before the data.
                    signed = true;
                    for (PGPSignature sig : list) {
                        if (prefixSig != null) break;
                        if (signerKeyId == 0) signerKeyId = sig.getKeyID();
                        PGPPublicKeyRing ring = repo.publicRingForKeyId(sig.getKeyID());
                        if (ring != null) {
                            sig.init(verifier, ring.getPublicKey(sig.getKeyID()));
                            prefixSig = sig;
                            signerRing = ring;
                            signerKeyId = sig.getKeyID();
                        }
                    }
                } else if (ops != null && signature == null) {
                    signature = invalid(signerRing, signerKeyId, null);
                    for (PGPSignature sig : list) {
                        if (sig.getKeyID() == ops.getKeyID()) {
                            signature = buildResult(ops.verify(sig), sig, signerRing);
                            break;
                        }
                    }
                }
            } else if (o instanceof PGPLiteralData) {
                PGPLiteralData ld = (PGPLiteralData) o;
                fileName = ld.getFileName();
                InputStream data = ld.getInputStream();
                byte[] buf = new byte[BUFFER];
                int n;
                while ((n = data.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    if (ops != null) ops.update(buf, 0, n);
                    if (prefixSig != null) prefixSig.update(buf, 0, n);
                }
                literalSeen = true;
                if (prefixSig != null) signature = buildResult(prefixSig.verify(), prefixSig, signerRing);
            }
            o = nextObject(factory);
        }
        if (!literalSeen) throw new PgpUserException("The message contains no data");
        if (signature == null) {
            if (!signed) {
                signature = SignatureResult.notSigned();
            } else if (signerRing == null) {
                signature = SignatureResult.unknownKey(signerKeyId, null);
            } else {
                signature = invalid(signerRing, signerKeyId, null); // OPS without signature
            }
        }
        return new DecryptionResult(fileName, signature);
    }

    private static Object nextObject(BcPGPObjectFactory factory) throws PgpUserException {
        try {
            return factory.nextObject();
        } catch (IOException | RuntimeException e) {
            throw new PgpUserException("The message is corrupted: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------------------------------
    // Signing
    // ------------------------------------------------------------------------------------------

    /** Creates a cleartext signed message (readable text + signature block). */
    public String clearSign(String text, Signer signer) throws IOException, PgpUserException {
        List<String> lines = canonicalLines(text);
        try {
            PGPSignatureGenerator gen = signatureGenerator(signer, PGPSignature.CANONICAL_TEXT_DOCUMENT);
            gen.update(String.join("\r\n", lines).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            sb.append(BEGIN_SIGNED).append('\n').append("Hash: SHA512\n\n");
            for (String line : lines) {
                if (line.startsWith("-")) sb.append("- ");
                sb.append(line).append('\n');
            }
            sb.append(KeyRepository.armor(gen.generate().getEncoded()));
            return sb.toString();
        } catch (PGPException e) {
            throw new PgpUserException("Signing failed: " + e.getMessage(), e);
        }
    }

    /** Creates a detached signature for a file. */
    public void signDetached(InputStream data, OutputStream sigOut, Signer signer, boolean armor)
            throws IOException, PgpUserException {
        try {
            PGPSignatureGenerator gen = signatureGenerator(signer, PGPSignature.BINARY_DOCUMENT);
            byte[] buf = new byte[BUFFER];
            int n;
            while ((n = data.read(buf)) != -1) gen.update(buf, 0, n);
            byte[] sig = gen.generate().getEncoded();
            if (armor) {
                sigOut.write(KeyRepository.armor(sig).getBytes(StandardCharsets.US_ASCII));
            } else {
                sigOut.write(sig);
            }
        } catch (PGPException e) {
            throw new PgpUserException("Signing failed: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------------------------------
    // Verification
    // ------------------------------------------------------------------------------------------

    /** Verifies a cleartext signed message or an armored signed (not encrypted) message. */
    public TextResult verifyText(String text) throws IOException, PgpUserException {
        if (text.contains(BEGIN_SIGNED)) return verifyClearSigned(text);
        if (text.contains(BEGIN_MESSAGE)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try {
                BcPGPObjectFactory factory = new BcPGPObjectFactory(
                        PGPUtil.getDecoderStream(textStream(text, BEGIN_MESSAGE)));
                Object first = nextObject(factory);
                while (first instanceof PGPMarker) first = nextObject(factory);
                if (first instanceof PGPEncryptedDataList) {
                    throw new PgpUserException("This message is encrypted. Decrypt it to check its signature.");
                }
                // Re-read from the start so readMessage sees every packet.
                factory = new BcPGPObjectFactory(PGPUtil.getDecoderStream(textStream(text, BEGIN_MESSAGE)));
                DecryptionResult r = readMessage(factory, out);
                return new TextResult(r.signature, out.toString(StandardCharsets.UTF_8.name()));
            } catch (PGPException e) {
                throw new PgpUserException("Verification failed: " + e.getMessage(), e);
            }
        }
        throw new PgpUserException("No OpenPGP signature found in the text");
    }

    private TextResult verifyClearSigned(String text) throws IOException, PgpUserException {
        String normalized = text.substring(text.indexOf(BEGIN_SIGNED))
                .replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);
        int i = 1;
        while (i < lines.length && !lines[i].trim().isEmpty()) i++; // armor headers ("Hash: ...")
        i++; // empty line separating headers and text
        List<String> body = new ArrayList<>();
        while (i < lines.length && !lines[i].trim().equals(BEGIN_SIGNATURE)) {
            String line = lines[i];
            if (line.startsWith("- ")) line = line.substring(2);
            body.add(stripTrailingWhitespace(line));
            i++;
        }
        if (i >= lines.length) throw new PgpUserException("The signature block is missing");
        StringBuilder sigBlock = new StringBuilder();
        for (; i < lines.length; i++) {
            sigBlock.append(lines[i]).append('\n');
            if (lines[i].trim().equals(END_SIGNATURE)) break;
        }
        PGPSignatureList sigs = readSignatures(
                new ByteArrayInputStream(sigBlock.toString().getBytes(StandardCharsets.US_ASCII)));
        byte[] signedBytes = String.join("\r\n", body).getBytes(StandardCharsets.UTF_8);
        SignatureResult result = verifyWith(sigs, new ByteArrayInputStream(signedBytes));
        return new TextResult(result, String.join("\n", body));
    }

    /** Verifies a detached signature (armored or binary) over a file. */
    public SignatureResult verifyDetached(InputStream data, InputStream signature)
            throws IOException, PgpUserException {
        return verifyWith(readSignatures(signature), data);
    }

    private SignatureResult verifyWith(PGPSignatureList sigs, InputStream data)
            throws IOException, PgpUserException {
        PGPSignature chosen = null;
        PGPPublicKeyRing ring = null;
        long firstKeyId = 0;
        for (PGPSignature sig : sigs) {
            if (firstKeyId == 0) firstKeyId = sig.getKeyID();
            PGPPublicKeyRing r = repo.publicRingForKeyId(sig.getKeyID());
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
            byte[] buf = new byte[BUFFER];
            int n;
            while ((n = data.read(buf)) != -1) chosen.update(buf, 0, n);
            return buildResult(chosen.verify(), chosen, ring);
        } catch (PGPException e) {
            return invalid(ring, chosen.getKeyID(), chosen.getCreationTime());
        }
    }

    private PGPSignatureList readSignatures(InputStream in) throws IOException, PgpUserException {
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
            throw new PgpUserException("Not a valid OpenPGP signature", e);
        }
        throw new PgpUserException("Not a valid OpenPGP signature");
    }

    private SignatureResult buildResult(boolean valid, PGPSignature sig, PGPPublicKeyRing ring) {
        if (!valid) return invalid(ring, sig.getKeyID(), sig.getCreationTime());
        PgpKeys.Analysis a = PgpKeys.analyze(ring, sig.getCreationTime());
        boolean keyUsableAtSigningTime = false;
        for (PGPPublicKey k : a.signingKeys) {
            if (k.getKeyID() == sig.getKeyID()) {
                keyUsableAtSigningTime = true;
                break;
            }
        }
        PgpKeys.Analysis now = PgpKeys.analyze(ring, new Date());
        boolean notValid = !keyUsableAtSigningTime || now.revoked;
        return new SignatureResult(SignatureResult.Status.VALID, a.primaryUserId,
                KeyRepository.fingerprintOf(ring.getPublicKey()), sig.getKeyID(),
                sig.getCreationTime(), notValid);
    }

    private SignatureResult invalid(PGPPublicKeyRing ring, long keyId, Date at) {
        String fp = ring != null ? KeyRepository.fingerprintOf(ring.getPublicKey()) : null;
        String uid = ring != null ? PgpKeys.analyze(ring, new Date()).primaryUserId : null;
        return new SignatureResult(SignatureResult.Status.INVALID, uid, fp, keyId, at, false);
    }

    // ------------------------------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------------------------------

    /** Splits text into lines, strips trailing whitespace and trailing empty lines. */
    static List<String> canonicalLines(String text) {
        String[] raw = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        List<String> lines = new ArrayList<>();
        for (String l : raw) lines.add(stripTrailingWhitespace(l));
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);
        return lines;
    }

    private static String stripTrailingWhitespace(String s) {
        int end = s.length();
        while (end > 0 && (s.charAt(end - 1) == ' ' || s.charAt(end - 1) == '\t')) end--;
        return s.substring(0, end);
    }

    private static OutputStream armored(OutputStream out) {
        return ArmoredOutputStream.builder().clearHeaders().build(nonClosing(out));
    }

    /** Prevents BC from closing the caller's stream; the caller owns it. */
    private static OutputStream nonClosing(OutputStream out) {
        return new FilterOutputStream(out) {
            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                out.write(b, off, len);
            }

            @Override
            public void close() throws IOException {
                flush();
            }
        };
    }
}
