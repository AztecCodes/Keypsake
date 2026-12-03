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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.domain.model.ImportResult;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.KeyType;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.domain.model.SignatureResult;
import com.aztec.pgpforandroid.domain.model.TextResult;

import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Checks that keys, messages and signatures interoperate with GnuPG in both directions.
 * Skipped automatically when {@code gpg} is not installed.
 */
public class GpgInteropTest {

    private static final String PASS = "interop-pass";
    private static File home;
    private static File work;
    private static KeyRepository repo;
    private static PgpService ops;
    private static PGPSecretKeyRing appEd;
    private static PGPSecretKeyRing appRsa;
    private static String gpgFp;

    @BeforeClass
    public static void setUp() throws Exception {
        assumeTrue("gpg not installed", gpgAvailable());
        home = Files.createTempDirectory(new File("/tmp").toPath(), "gpgt").toFile();
        // On GitHub's Ubuntu 26.04 runners (GnuPG 2.4.8), an agent started without a log file
        // rejected correctly imported Cv25519 keys with "Bad passphrase". The same keys work with
        // a log file, with agent debug output and with GnuPG 2.4.4; the cause lies inside GnuPG.
        // The agent therefore gets a log file, and no smartcard daemon (none is installed).
        Files.write(new File(home, "gpg-agent.conf").toPath(),
                ("log-file " + new File(home, "agent.log").getPath() + "\ndisable-scdaemon\n")
                        .getBytes(StandardCharsets.UTF_8));
        work = Files.createTempDirectory("p4a-work").toFile();
        repo = new KeyRepository(new File(work, "keys"));
        ops = new PgpService(repo);

        appEd = new KeyGenerator().generate("App Ed <app-ed@example.org>", PASS.toCharArray(), KeyType.ED25519, 0);
        appRsa = new KeyGenerator().generate("App Rsa <app-rsa@example.org>", PASS.toCharArray(), KeyType.RSA_3072, 0);
        repo.addKeyPair(appEd);
        repo.addKeyPair(appRsa);

        // GnuPG imports the app's public keys...
        for (PGPSecretKeyRing k : Arrays.asList(appEd, appRsa)) {
            gpg(repo.exportPublicArmored(fp(k)).getBytes(StandardCharsets.US_ASCII), "--import");
        }
        // ...and creates its own Ed25519/Cv25519 key the way users usually do.
        gpg(null, "--passphrase", PASS, "--quick-gen-key", "Gpg User <gpg@example.org>", "ed25519", "sign,cert", "never");
        String colons = gpg(null, "--with-colons", "--list-secret-keys", "gpg@example.org");
        for (String line : colons.split("\n")) {
            if (line.startsWith("fpr:")) {
                gpgFp = line.split(":")[9];
                break;
            }
        }
        gpg(null, "--passphrase", PASS, "--quick-add-key", gpgFp, "cv25519", "encr", "never");

        // The app imports GnuPG's key pair (public + passphrase protected secret).
        String exported = gpg(null, "--armor", "--export", gpgFp)
                + gpg(null, "--armor", "--passphrase", PASS, "--export-secret-keys", gpgFp);
        ImportResult r = repo.importKeys(new ByteArrayInputStream(exported.getBytes(StandardCharsets.US_ASCII)));
        assertEquals(1, r.secretKeys);
    }

    @AfterClass
    public static void tearDown() throws Exception {
        if (home != null) {
            new ProcessBuilder("gpgconf", "--homedir", home.getPath(), "--kill", "gpg-agent").start().waitFor();
            deleteRecursively(home);
            deleteRecursively(work);
        }
    }

    @Test
    public void importedGnupgKeyIsUsable() throws Exception {
        KeyInfo info = repo.info(gpgFp);
        assertEquals("Ed25519 / Cv25519", info.algorithm);
        assertTrue(info.hasSecret);
        assertTrue(info.canEncrypt);
        assertTrue(info.canSign);
    }

    @Test
    public void gnupgEncryptsAppDecrypts() throws Exception {
        for (PGPSecretKeyRing k : Arrays.asList(appEd, appRsa)) {
            String uid = k.getPublicKey().getUserIDs().next();
            String msg = gpg("Hallo from GnuPG\n".getBytes(StandardCharsets.UTF_8),
                    "--armor", "--trust-model", "always", "--encrypt", "--recipient", uid);
            TextResult r = ops.decryptText(msg, PASS.toCharArray());
            assertEquals("Hallo from GnuPG\n", r.text);
        }
    }

    @Test
    public void gnupgSignsAndEncryptsAppVerifies() throws Exception {
        String msg = gpg("signed+encrypted".getBytes(StandardCharsets.UTF_8),
                "--armor", "--trust-model", "always", "--passphrase", PASS, "--local-user", gpgFp,
                "--sign", "--encrypt", "--recipient", fp(appEd));
        TextResult r = ops.decryptText(msg, PASS.toCharArray());
        assertEquals("signed+encrypted", r.text);
        assertEquals(SignatureResult.Status.VALID, r.signature.status);
        assertEquals(gpgFp, r.signature.signerFingerprint);
    }

    @Test
    public void appEncryptsAndSignsGnupgDecrypts() throws Exception {
        UnlockedSigningKey signer = ops.unlockSigner(fp(appRsa), PASS.toCharArray());
        String msg = ops.encryptText("from the app ✓", Collections.singletonList(gpgFp), signer);
        String status = gpgStatus(msg.getBytes(StandardCharsets.US_ASCII), "--passphrase", PASS, "--decrypt");
        assertTrue(status, status.contains("[GNUPG:] GOODSIG"));
        assertTrue(status, status.contains("[GNUPG:] DECRYPTION_OKAY"));

        String plain = gpg(msg.getBytes(StandardCharsets.US_ASCII), "--passphrase", PASS, "--decrypt");
        assertEquals("from the app ✓", plain);
    }

    @Test
    public void appEncryptedFileDecryptsInGnupg() throws Exception {
        byte[] data = new byte[200_000];
        new java.util.Random(5).nextBytes(data);
        ByteArrayOutputStream enc = new ByteArrayOutputStream();
        ops.encrypt(new ByteArrayInputStream(data), enc, Collections.singletonList(gpgFp), null, false, false, "data.bin");
        File out = new File(work, "data.out");
        gpg(enc.toByteArray(), "--passphrase", PASS, "--output", out.getPath(), "--decrypt");
        assertTrue(Arrays.equals(data, Files.readAllBytes(out.toPath())));
    }

    @Test
    public void clearSignaturesBothWays() throws Exception {
        // App signs -> GnuPG verifies
        String signed = ops.clearSign("- starts with dash\ntrailing spaces   \nend",
                ops.unlockSigner(fp(appEd), PASS.toCharArray()));
        String status = gpgStatus(signed.getBytes(StandardCharsets.UTF_8), "--verify");
        assertTrue(status, status.contains("[GNUPG:] GOODSIG"));

        // GnuPG signs -> app verifies
        String gpgSigned = gpg("Line one\n- dash line\nLine three\n".getBytes(StandardCharsets.UTF_8),
                "--passphrase", PASS, "--local-user", gpgFp, "--clearsign");
        TextResult r = ops.verifyText(gpgSigned);
        assertEquals(SignatureResult.Status.VALID, r.signature.status);
        assertEquals("Line one\n- dash line\nLine three", r.text);
    }

    @Test
    public void detachedSignaturesBothWays() throws Exception {
        byte[] data = "some file\r\nwith CRLF\n".getBytes(StandardCharsets.UTF_8);
        File dataFile = new File(work, "file.txt");
        Files.write(dataFile.toPath(), data);

        ByteArrayOutputStream sig = new ByteArrayOutputStream();
        ops.signDetached(new ByteArrayInputStream(data), sig, ops.unlockSigner(fp(appRsa), PASS.toCharArray()), true);
        File sigFile = new File(work, "file.txt.asc");
        Files.write(sigFile.toPath(), sig.toByteArray());
        String status = gpgStatus(null, "--verify", sigFile.getPath(), dataFile.getPath());
        assertTrue(status, status.contains("[GNUPG:] GOODSIG"));

        File gpgSig = new File(work, "file.txt.sig");
        gpg(null, "--passphrase", PASS, "--local-user", gpgFp, "--output", gpgSig.getPath(),
                "--detach-sign", dataFile.getPath());
        SignatureResult r = ops.verifyDetached(new ByteArrayInputStream(data), Files.newInputStream(gpgSig.toPath()));
        assertEquals(SignatureResult.Status.VALID, r.status);
    }

    @Test
    public void gnupgUnderstandsEditedKeys() throws Exception {
        KeyEditor editor = new KeyEditor();
        PGPSecretKeyRing ring = new KeyGenerator().generate("Edit Me <edit@example.org>", PASS.toCharArray(),
                KeyType.ED25519, 365L * 86400);
        String fp = repo.addKeyPair(ring);

        // New expiration date is visible to GnuPG (field 7 of the "pub" line).
        long expires = System.currentTimeMillis() / 1000 + 3 * 365L * 86400;
        repo.updateKeyPair(editor.setExpiration(repo.secretRing(fp), PASS.toCharArray(), new java.util.Date(expires * 1000)));
        gpg(repo.exportPublicArmored(fp).getBytes(StandardCharsets.US_ASCII), "--import");
        String pub = pubLine(fp);
        assertEquals(pub, expires, Long.parseLong(pub.split(":")[6]), 2);

        // A changed passphrase protects the exported private key, GnuPG can use it to decrypt.
        repo.updateKeyPair(editor.changePassphrase(repo.secretRing(fp), PASS.toCharArray(), "brand new pass".toCharArray()));
        gpg(repo.exportSecretArmored(fp).getBytes(StandardCharsets.US_ASCII), "--passphrase", "brand new pass", "--import");
        String msg = ops.encryptText("to edited key", Collections.singletonList(fp), null);
        assertEquals("to edited key", gpg(msg.getBytes(StandardCharsets.US_ASCII),
                "--passphrase", "brand new pass", "--decrypt"));

        // Revocation is recognized (validity "r").
        repo.updateKeyPair(editor.revoke(repo.secretRing(fp), "brand new pass".toCharArray(),
                com.aztec.pgpforandroid.domain.model.RevocationReason.RETIRED));
        gpg(repo.exportPublicArmored(fp).getBytes(StandardCharsets.US_ASCII), "--import");
        assertEquals("r", pubLine(fp).split(":")[1]);
    }

    private static String pubLine(String fp) throws Exception {
        for (String line : gpg(null, "--with-colons", "--list-keys", fp).split("\n")) {
            if (line.startsWith("pub:")) return line;
        }
        throw new AssertionError("key not in GnuPG");
    }

    @Test
    public void inlineSignedMessageFromGnupgVerifies() throws Exception {
        String signed = gpg("inline signed".getBytes(StandardCharsets.UTF_8),
                "--armor", "--passphrase", PASS, "--local-user", gpgFp, "--sign");
        TextResult r = ops.verifyText(signed);
        assertEquals(SignatureResult.Status.VALID, r.signature.status);
        assertEquals("inline signed", r.text);
    }

    // ------------------------------------------------------------------------------------------

    private static String fp(PGPSecretKeyRing k) {
        return KeyRings.fingerprintOf(k.getPublicKey());
    }

    private static boolean gpgAvailable() {
        try {
            return new ProcessBuilder("gpg", "--version").start().waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static String gpg(byte[] stdin, String... args) throws Exception {
        Result r = run(stdin, false, args);
        if (r.exit != 0) throw new AssertionError("gpg " + String.join(" ", args) + " failed:\n" + r.err);
        return r.out;
    }

    /** Runs gpg with --status-fd 1 and returns stdout+stderr, regardless of exit code. */
    private static String gpgStatus(byte[] stdin, String... args) throws Exception {
        Result r = run(stdin, true, args);
        return r.out + r.err;
    }

    private static final class Result {
        int exit;
        String out;
        String err;
    }

    private static Result run(byte[] stdin, boolean status, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(Arrays.asList("gpg", "--homedir", home.getPath(), "--batch",
                "--yes", "--pinentry-mode", "loopback"));
        if (status) cmd.addAll(Arrays.asList("--status-fd", "2"));
        cmd.addAll(Arrays.asList(args));
        Process p = new ProcessBuilder(cmd).start();
        if (stdin != null) p.getOutputStream().write(stdin);
        p.getOutputStream().close();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        Thread t = new Thread(() -> copyQuietly(p.getErrorStream(), err));
        t.start();
        copyQuietly(p.getInputStream(), out);
        t.join();
        assertTrue(p.waitFor(60, TimeUnit.SECONDS));
        Result r = new Result();
        r.exit = p.exitValue();
        r.out = out.toString(StandardCharsets.UTF_8.name());
        r.err = err.toString(StandardCharsets.UTF_8.name());
        return r;
    }

    private static void copyQuietly(InputStream in, ByteArrayOutputStream out) {
        try {
            Armor.copy(in, out);
        } catch (IOException ignored) {
            // process ended
        }
    }

    private static void deleteRecursively(File f) {
        File[] children = f.listFiles();
        if (children != null) for (File c : children) deleteRecursively(c);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
