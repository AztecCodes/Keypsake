package com.aztec.pgpforandroid.ui.file;

import android.app.Application;
import android.content.ContentResolver;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.DecryptionResult;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.crypto.PgpOperations;
import com.aztec.pgpforandroid.crypto.PgpUserException;
import com.aztec.pgpforandroid.crypto.SignatureResult;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.PickedFile;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;
import com.aztec.pgpforandroid.ui.common.UiUtils;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;

/**
 * File encryption/decryption. Files are streamed through the Storage Access Framework, so
 * arbitrarily large files work and no storage permission is required.
 *
 * <p>Decryption first writes to a private temporary file; only after the integrity check
 * succeeded the user is asked where to save it. That way no partial or tampered plaintext ends up
 * in shared storage.
 */
public class FileViewModel extends TaskViewModel {

    private final MutableLiveData<PickedFile> file = new MutableLiveData<>();
    private final MutableLiveData<Event<KeyInfo>> passphraseNeeded = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> saveDecrypted = new MutableLiveData<>();
    private final MutableLiveData<String> resultText = new MutableLiveData<>();
    private final MutableLiveData<SignatureResult> signature = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> pickEncryptedOutput = new MutableLiveData<>();

    String recipient;
    String signer;
    boolean armor;
    /** Passphrase of the signing key while the user picks the output location. */
    char[] pendingSignPassphrase;
    private File decryptedTemp;

    private static final class Decrypted {
        final File file;
        final DecryptionResult result;

        Decrypted(File file, DecryptionResult result) {
            this.file = file;
            this.result = result;
        }
    }

    public FileViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<PickedFile> file() {
        return file;
    }

    public LiveData<Event<KeyInfo>> passphraseNeeded() {
        return passphraseNeeded;
    }

    /** Suggested file name; the UI should ask where to save the decrypted file. */
    public LiveData<Event<String>> saveDecrypted() {
        return saveDecrypted;
    }

    /** Suggested name; the UI should ask where to save the encrypted file. */
    public LiveData<Event<String>> pickEncryptedOutput() {
        return pickEncryptedOutput;
    }

    /** Encrypt without signing: ask for the output location right away. */
    void requestEncrypt() {
        cancelPendingSign();
        pickEncryptedOutput.setValue(new Event<>(encryptedName()));
    }

    /** Encrypt and sign: check the passphrase before asking for the output location. */
    void requestSignedEncrypt(char[] passphrase) {
        String fp = signer;
        launch(() -> {
            app().pgp().unlockSigner(fp, passphrase);
            return true;
        }, ok -> {
            pendingSignPassphrase = passphrase;
            pickEncryptedOutput.setValue(new Event<>(encryptedName()));
        }, e -> {
            Arrays.fill(passphrase, '\0');
            message(describe(e));
        });
    }

    public LiveData<String> resultText() {
        return resultText;
    }

    public LiveData<SignatureResult> signature() {
        return signature;
    }

    void setFile(PickedFile f) {
        file.setValue(f);
        resultText.setValue(null);
        signature.setValue(null);
    }

    String encryptedName() {
        PickedFile f = file.getValue();
        return (f == null ? "file" : f.name) + (armor ? ".asc" : ".pgp");
    }

    void encrypt(ContentResolver resolver, Uri output) {
        PickedFile in = file.getValue();
        String to = recipient;
        String from = pendingSignPassphrase != null ? signer : null;
        char[] pass = pendingSignPassphrase;
        pendingSignPassphrase = null;
        boolean asciiArmor = armor;
        if (in == null) return;
        resultText.setValue(null);
        signature.setValue(null);
        launch(() -> {
            try (InputStream is = open(resolver, in.uri);
                 OutputStream os = create(resolver, output)) {
                PgpOperations.Signer s = from != null ? app().pgp().unlockSigner(from, pass) : null;
                app().pgp().encrypt(is, os, Collections.singletonList(to), s, asciiArmor, false, in.name);
                return output;
            } catch (Exception e) {
                UiUtils.deleteQuietly(getApplication(), output);
                throw e;
            } finally {
                if (pass != null) Arrays.fill(pass, '\0');
            }
        }, u -> {
            resultText.setValue(getApplication().getString(R.string.file_encrypted));
            message(R.string.file_encrypted);
        });
    }

    void cancelPendingSign() {
        if (pendingSignPassphrase != null) Arrays.fill(pendingSignPassphrase, '\0');
        pendingSignPassphrase = null;
    }

    /** Step 1: which key is needed for this file? */
    void prepareDecrypt(ContentResolver resolver) {
        PickedFile in = file.getValue();
        if (in == null) return;
        launch(() -> {
            try (InputStream is = open(resolver, in.uri)) {
                return app().keys().info(app().pgp().findDecryptionKey(is));
            }
        }, key -> passphraseNeeded.setValue(new Event<>(key)));
    }

    /** Step 2: decrypt to a private temp file and verify integrity + signature. */
    void decrypt(ContentResolver resolver, char[] passphrase) {
        PickedFile in = file.getValue();
        if (in == null) return;
        resultText.setValue(null);
        signature.setValue(null);
        deleteTemp();
        launch(() -> {
            File dir = new File(getApplication().getCacheDir(), "decrypted");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            File tmp = File.createTempFile("plain", ".tmp", dir);
            try (InputStream is = open(resolver, in.uri);
                 OutputStream os = new BufferedOutputStream(new FileOutputStream(tmp))) {
                return new Decrypted(tmp, app().pgp().decrypt(is, os, passphrase));
            } catch (Exception e) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                throw e;
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, res -> {
            decryptedTemp = res.file;
            DecryptionResult r = res.result;
            signature.setValue(r.signature.status == SignatureResult.Status.NOT_SIGNED ? null : r.signature);
            String name = safeName(r.fileName);
            if (name == null) name = UiUtils.decryptedName(in.name);
            saveDecrypted.setValue(new Event<>(name));
        });
    }

    /** Step 3: copy the verified plaintext to the location chosen by the user. */
    void saveDecryptedTo(ContentResolver resolver, Uri output) {
        File tmp = decryptedTemp;
        decryptedTemp = null;
        if (tmp == null) return;
        if (output == null) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            message(R.string.file_save_cancelled);
            return;
        }
        launch(() -> {
            try (InputStream is = new FileInputStream(tmp); OutputStream os = create(resolver, output)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = is.read(buf)) != -1) os.write(buf, 0, n);
                return output;
            } catch (Exception e) {
                UiUtils.deleteQuietly(getApplication(), output);
                throw e;
            } finally {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        }, u -> {
            resultText.setValue(getApplication().getString(R.string.file_decrypted));
            message(R.string.file_decrypted);
        });
    }

    @Override
    protected void onCleared() {
        cancelPendingSign();
        deleteTemp();
    }

    private void deleteTemp() {
        if (decryptedTemp != null) {
            //noinspection ResultOfMethodCallIgnored
            decryptedTemp.delete();
            decryptedTemp = null;
        }
    }

    /** Only use the name stored in the message if it is a plain file name. */
    private static String safeName(String name) {
        if (name == null) return null;
        String n = name.trim();
        if (n.isEmpty() || n.equals("_CONSOLE") || n.contains("/") || n.contains("\\")
                || n.startsWith(".") || n.length() > 200) {
            return null;
        }
        return n;
    }

    static InputStream open(ContentResolver resolver, Uri uri) throws IOException, PgpUserException {
        InputStream in = resolver.openInputStream(uri);
        if (in == null) throw new PgpUserException("Can't open the file");
        return new BufferedInputStream(in, 64 * 1024);
    }

    static OutputStream create(ContentResolver resolver, Uri uri) throws IOException, PgpUserException {
        OutputStream out = resolver.openOutputStream(uri, "wt");
        if (out == null) throw new PgpUserException("Can't write the file");
        return new BufferedOutputStream(out, 64 * 1024);
    }

    /** Removes leftovers from a previous run (e.g. if the app was killed while decrypting). */
    public static void cleanTempFiles(File cacheDir) {
        File[] files = new File(cacheDir, "decrypted").listFiles();
        if (files != null) for (File f : files) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }
}
