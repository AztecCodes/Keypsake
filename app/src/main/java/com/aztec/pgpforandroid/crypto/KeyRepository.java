package com.aztec.pgpforandroid.crypto;

import org.bouncycastle.bcpg.ArmoredOutputStream;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;
import org.bouncycastle.openpgp.operator.bc.BcKeyFingerprintCalculator;
import org.bouncycastle.util.encoders.Hex;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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
 * Stores public and secret key rings in two files in app-private storage.
 *
 * <p>Secret keys stay encrypted with the user's passphrase (S2K) at rest. All methods are
 * thread-safe.
 */
public final class KeyRepository {

    private static final int MAX_IMPORT_BYTES = 10 * 1024 * 1024;
    private static final Pattern ARMOR_BLOCK = Pattern.compile(
            "-----BEGIN PGP (PUBLIC|PRIVATE) KEY BLOCK-----.*?-----END PGP \\1 KEY BLOCK-----",
            Pattern.DOTALL);

    private final File publicFile;
    private final File secretFile;
    private final BcKeyFingerprintCalculator fpCalc = new BcKeyFingerprintCalculator();

    /** Keyed by upper-case hex fingerprint of the primary key. */
    private Map<String, PGPPublicKeyRing> publicRings;
    private Map<String, PGPSecretKeyRing> secretRings;

    /** Summary of an import. */
    public static final class ImportResult {
        public final List<String> imported = new ArrayList<>();
        public final List<String> updated = new ArrayList<>();
        public int secretKeys;

        public int total() {
            return imported.size() + updated.size();
        }
    }

    public KeyRepository(File directory) {
        //noinspection ResultOfMethodCallIgnored
        directory.mkdirs();
        this.publicFile = new File(directory, "pubring.pgp");
        this.secretFile = new File(directory, "secring.pgp");
    }

    // ------------------------------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------------------------------

    /** All keys, key pairs first, then sorted by name. */
    public synchronized List<KeyInfo> listKeys() throws IOException {
        load();
        Date now = new Date();
        List<KeyInfo> result = new ArrayList<>();
        for (Map.Entry<String, PGPPublicKeyRing> e : publicRings.entrySet()) {
            result.add(PgpKeys.describe(e.getValue(), secretRings.get(e.getKey()), now));
        }
        result.sort(Comparator.<KeyInfo, Boolean>comparing(k -> !k.hasSecret)
                .thenComparing(k -> (k.name.isEmpty() ? k.email : k.name).toLowerCase(Locale.ROOT)));
        return result;
    }

    public synchronized KeyInfo info(String fingerprint) throws IOException, PgpUserException {
        return PgpKeys.describe(publicRing(fingerprint), secretRingOrNull(fingerprint), new Date());
    }

    public synchronized PGPPublicKeyRing publicRing(String fingerprint) throws IOException, PgpUserException {
        load();
        PGPPublicKeyRing ring = publicRings.get(normalize(fingerprint));
        if (ring == null) throw new PgpUserException("Key not found");
        return ring;
    }

    public synchronized PGPSecretKeyRing secretRingOrNull(String fingerprint) throws IOException {
        load();
        return secretRings.get(normalize(fingerprint));
    }

    public synchronized PGPSecretKeyRing secretRing(String fingerprint) throws IOException, PgpUserException {
        PGPSecretKeyRing ring = secretRingOrNull(fingerprint);
        if (ring == null) throw new PgpUserException("No private key available for this key");
        return ring;
    }

    /** Finds the public key ring that contains a (sub)key with the given key ID. */
    public synchronized PGPPublicKeyRing publicRingForKeyId(long keyId) throws IOException {
        load();
        for (PGPPublicKeyRing ring : publicRings.values()) {
            if (ring.getPublicKey(keyId) != null) return ring;
        }
        return null;
    }

    /** Finds the secret key ring that contains a (sub)key with the given key ID. */
    public synchronized PGPSecretKeyRing secretRingForKeyId(long keyId) throws IOException {
        load();
        for (PGPSecretKeyRing ring : secretRings.values()) {
            PGPSecretKey key = ring.getSecretKey(keyId);
            if (key != null) return ring;
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------
    // Modifications
    // ------------------------------------------------------------------------------------------

    /** Stores a freshly generated key pair and returns its fingerprint. */
    public synchronized String addKeyPair(PGPSecretKeyRing secret) throws IOException {
        load();
        String fp = fingerprintOf(secret.getPublicKey());
        secretRings.put(fp, secret);
        publicRings.put(fp, PgpKeys.publicRingOf(secret));
        save();
        return fp;
    }

    /**
     * Imports all public and/or secret keys found in {@code data} (ASCII armored or binary,
     * several keys/blocks allowed). Existing public keys are merged with the imported copy.
     */
    public synchronized ImportResult importKeys(InputStream data) throws IOException, PgpUserException {
        byte[] bytes = readLimited(data);
        List<Object> objects = new ArrayList<>();
        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        Matcher m = ARMOR_BLOCK.matcher(text);
        boolean armored = false;
        while (m.find()) {
            armored = true;
            parseKeyObjects(m.group().getBytes(StandardCharsets.ISO_8859_1), objects);
        }
        if (!armored) parseKeyObjects(bytes, objects);
        if (objects.isEmpty()) throw new PgpUserException("No OpenPGP key found");

        load();
        ImportResult result = new ImportResult();
        for (Object o : objects) {
            PGPPublicKeyRing pub;
            if (o instanceof PGPSecretKeyRing) {
                PGPSecretKeyRing secret = (PGPSecretKeyRing) o;
                String fp = fingerprintOf(secret.getPublicKey());
                secretRings.put(fp, secret);
                result.secretKeys++;
                pub = PgpKeys.publicRingOf(secret);
            } else {
                pub = (PGPPublicKeyRing) o;
            }
            String fp = fingerprintOf(pub.getPublicKey());
            PGPPublicKeyRing existing = publicRings.get(fp);
            if (existing != null) {
                try {
                    pub = PGPPublicKeyRing.join(existing, pub, true, true);
                } catch (PGPException | IllegalArgumentException e) {
                    // Can't merge (should not happen for identical fingerprints): keep imported copy.
                }
                if (!result.updated.contains(fp) && !result.imported.contains(fp)) result.updated.add(fp);
            } else if (!result.imported.contains(fp)) {
                result.imported.add(fp);
            }
            publicRings.put(fp, pub);
        }
        save();
        return result;
    }

    /** Deletes a key (public and, if present, secret part). */
    public synchronized void delete(String fingerprint) throws IOException {
        load();
        String fp = normalize(fingerprint);
        publicRings.remove(fp);
        secretRings.remove(fp);
        save();
    }

    // ------------------------------------------------------------------------------------------
    // Export
    // ------------------------------------------------------------------------------------------

    /** ASCII armored public key. */
    public String exportPublicArmored(String fingerprint) throws IOException, PgpUserException {
        PGPPublicKeyRing ring = publicRing(fingerprint);
        return armor(ring.getEncoded());
    }

    /** Compact binary public key without third-party certifications, used for QR codes. */
    public byte[] exportPublicMinimal(String fingerprint) throws IOException, PgpUserException {
        return PgpKeys.stripThirdPartySignatures(publicRing(fingerprint)).getEncoded();
    }

    /** ASCII armored secret key (still protected by its passphrase). */
    public String exportSecretArmored(String fingerprint) throws IOException, PgpUserException {
        PGPSecretKeyRing ring = secretRing(fingerprint);
        return armor(ring.getEncoded());
    }

    public static String armor(byte[] data) throws IOException {
        ByteArrayOutputStream bout = new ByteArrayOutputStream();
        try (ArmoredOutputStream aout = ArmoredOutputStream.builder().clearHeaders().build(bout)) {
            aout.write(data);
        }
        return bout.toString(StandardCharsets.US_ASCII.name());
    }

    public static String fingerprintOf(PGPPublicKey key) {
        return Hex.toHexString(key.getFingerprint()).toUpperCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------------------------------

    private void parseKeyObjects(byte[] data, List<Object> out) throws IOException {
        try (InputStream in = PGPUtil.getDecoderStream(new ByteArrayInputStream(data))) {
            BcPGPObjectFactory factory = new BcPGPObjectFactory(in);
            Object o;
            while (true) {
                try {
                    o = factory.nextObject();
                } catch (IOException | RuntimeException e) {
                    if (out.isEmpty()) throw new IOException("Invalid key data: " + e.getMessage(), e);
                    break; // trailing garbage after valid keys
                }
                if (o == null) break;
                if (o instanceof PGPPublicKeyRing || o instanceof PGPSecretKeyRing) out.add(o);
            }
        }
    }

    private void load() throws IOException {
        if (publicRings != null) return;
        Map<String, PGPPublicKeyRing> pubs = new LinkedHashMap<>();
        Map<String, PGPSecretKeyRing> secs = new LinkedHashMap<>();
        for (Object o : readRingFile(publicFile)) {
            if (o instanceof PGPPublicKeyRing) {
                PGPPublicKeyRing r = (PGPPublicKeyRing) o;
                pubs.put(fingerprintOf(r.getPublicKey()), r);
            }
        }
        for (Object o : readRingFile(secretFile)) {
            if (o instanceof PGPSecretKeyRing) {
                PGPSecretKeyRing r = (PGPSecretKeyRing) o;
                String fp = fingerprintOf(r.getPublicKey());
                secs.put(fp, r);
                if (!pubs.containsKey(fp)) pubs.put(fp, PgpKeys.publicRingOf(r));
            }
        }
        publicRings = pubs;
        secretRings = secs;
    }

    private List<Object> readRingFile(File file) throws IOException {
        List<Object> out = new ArrayList<>();
        if (!file.exists()) return out;
        try (InputStream in = new FileInputStream(file)) {
            BcPGPObjectFactory factory = new BcPGPObjectFactory(in);
            Object o;
            while ((o = factory.nextObject()) != null) out.add(o);
        }
        return out;
    }

    private void save() throws IOException {
        ByteArrayOutputStream pub = new ByteArrayOutputStream();
        for (PGPPublicKeyRing r : publicRings.values()) r.encode(pub, true);
        ByteArrayOutputStream sec = new ByteArrayOutputStream();
        for (PGPSecretKeyRing r : secretRings.values()) r.encode(sec);
        writeAtomically(publicFile, pub.toByteArray());
        writeAtomically(secretFile, sec.toByteArray());
    }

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

    private static byte[] readLimited(InputStream in) throws IOException, PgpUserException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
            if (out.size() > MAX_IMPORT_BYTES) throw new PgpUserException("File is too large to be a key");
        }
        return out.toByteArray();
    }

    private static String normalize(String fingerprint) {
        return fingerprint.replace(" ", "").toUpperCase(Locale.ROOT);
    }

    /** Copies a stream (helper shared by the crypto operations). */
    static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
    }
}
