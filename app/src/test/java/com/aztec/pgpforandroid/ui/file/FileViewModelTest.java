package com.aztec.pgpforandroid.ui.file;

import static com.aztec.pgpforandroid.ui.TestUtil.waitFor;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ContentResolver;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.crypto.KeyType;
import com.aztec.pgpforandroid.crypto.PgpKeys;
import com.aztec.pgpforandroid.crypto.SignatureResult;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.PickedFile;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.file.Files;
import java.util.Random;

/** Encrypt a file, decrypt it again and save the result, like the Files screen does. */
@RunWith(AndroidJUnit4.class)
public class FileViewModelTest {

    @Before
    public void setUp() throws Exception {
        com.aztec.pgpforandroid.ui.TestUtil.resetAppState();
    }

    @Test
    public void encryptSignDecryptSave() throws Exception {
        PgpApp app = ApplicationProvider.getApplicationContext();
        char[] pass = "file pass".toCharArray();
        String fp = app.keys().addKeyPair(PgpKeys.generate("Fiona <f@example.org>", pass, KeyType.ED25519, 0));
        ContentResolver resolver = app.getContentResolver();

        File dir = Files.createTempDirectory("files").toFile();
        File plain = new File(dir, "report.pdf");
        byte[] data = new byte[700_000];
        new Random(9).nextBytes(data);
        Files.write(plain.toPath(), data);

        FileViewModel vm = new FileViewModel(app);
        vm.setFile(new PickedFile(app, Uri.fromFile(plain)));
        vm.recipient = fp;
        vm.signer = fp;
        vm.armor = true;
        assertEquals("report.pdf.asc", vm.encryptedName());

        // Encrypt + sign
        File encrypted = new File(dir, vm.encryptedName());
        vm.pendingSignPassphrase = pass.clone();
        vm.encrypt(resolver, Uri.fromFile(encrypted));
        waitFor(() -> vm.resultText().getValue() != null, "encryption");
        assertTrue(new String(Files.readAllBytes(encrypted.toPath()), "US-ASCII").startsWith("-----BEGIN PGP MESSAGE-----"));

        // Decrypt: find key -> passphrase -> temp file -> save
        vm.setFile(new PickedFile(app, Uri.fromFile(encrypted)));
        vm.prepareDecrypt(resolver);
        waitFor(() -> vm.passphraseNeeded().getValue() != null, "key lookup");
        KeyInfo key = vm.passphraseNeeded().getValue().consume();
        assertEquals(fp, key.fingerprint);

        vm.decrypt(resolver, pass.clone());
        waitFor(() -> vm.saveDecrypted().getValue() != null, "decryption");
        Event<String> save = vm.saveDecrypted().getValue();
        assertEquals("report.pdf", save.consume()); // original name stored in the message
        assertEquals(SignatureResult.Status.VALID, vm.signature().getValue().status);

        File out = new File(dir, "restored.pdf");
        vm.saveDecryptedTo(resolver, Uri.fromFile(out));
        waitFor(() -> vm.resultText().getValue() != null, "save");
        assertArrayEquals(data, Files.readAllBytes(out.toPath()));
        File[] leftovers = new File(app.getCacheDir(), "decrypted").listFiles();
        assertTrue("temp file must be deleted", leftovers == null || leftovers.length == 0);
    }

    @Test
    public void wrongPassphraseLeavesNoTempFile() throws Exception {
        PgpApp app = ApplicationProvider.getApplicationContext();
        char[] pass = "file pass".toCharArray();
        String fp = app.keys().addKeyPair(PgpKeys.generate("Gus <g@example.org>", pass, KeyType.ED25519, 0));
        File dir = Files.createTempDirectory("files").toFile();
        File plain = new File(dir, "a.txt");
        Files.write(plain.toPath(), "abc".getBytes());
        File enc = new File(dir, "a.txt.pgp");

        FileViewModel vm = new FileViewModel(app);
        vm.setFile(new PickedFile(app, Uri.fromFile(plain)));
        vm.recipient = fp;
        vm.encrypt(app.getContentResolver(), Uri.fromFile(enc));
        waitFor(() -> vm.resultText().getValue() != null, "encryption");

        vm.setFile(new PickedFile(app, Uri.fromFile(enc)));
        vm.decrypt(app.getContentResolver(), "wrong".toCharArray());
        waitFor(() -> !vm.busy().getValue(), "decryption attempt");
        assertEquals("Wrong passphrase", vm.messages().getValue().consume());
        assertNull(vm.saveDecrypted().getValue());
        File[] leftovers = new File(app.getCacheDir(), "decrypted").listFiles();
        assertTrue(leftovers == null || leftovers.length == 0);
    }

    @Test
    public void wrongSigningPassphraseIsRejectedBeforeChoosingOutput() throws Exception {
        PgpApp app = ApplicationProvider.getApplicationContext();
        String fp = app.keys().addKeyPair(PgpKeys.generate("Hal <h@example.org>", "right".toCharArray(), KeyType.ED25519, 0));
        File plain = new File(Files.createTempDirectory("files").toFile(), "x.txt");
        Files.write(plain.toPath(), "x".getBytes());
        FileViewModel vm = new FileViewModel(app);
        vm.setFile(new PickedFile(app, Uri.fromFile(plain)));
        vm.recipient = fp;
        vm.signer = fp;

        vm.requestSignedEncrypt("wrong".toCharArray());
        waitFor(() -> !vm.busy().getValue(), "check");
        assertEquals("Wrong passphrase", vm.messages().getValue().consume());
        assertNull(vm.pickEncryptedOutput().getValue());

        vm.requestSignedEncrypt("right".toCharArray());
        waitFor(() -> vm.pickEncryptedOutput().getValue() != null, "output picker");
        assertEquals("x.txt.pgp", vm.pickEncryptedOutput().getValue().consume());
    }
}
