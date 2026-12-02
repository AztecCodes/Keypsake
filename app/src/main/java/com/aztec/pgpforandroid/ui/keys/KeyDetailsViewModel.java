package com.aztec.pgpforandroid.ui.keys;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.documents.DocumentRepository;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.domain.model.PgpUserException;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** State and actions of the key details screen. */
public class KeyDetailsViewModel extends TaskViewModel {

    private final KeyRepository keys;
    private final DocumentRepository documents;
    private final MutableLiveData<KeyInfo> key = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> deleted = new MutableLiveData<>();
    private String fingerprint;
    /** ASCII armored public key, loaded together with the key info (for copy/share). */
    private volatile String publicArmored;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param keys      keyring
     * @param documents document access for exports
     * @param executors threads
     */
    public KeyDetailsViewModel(KeyRepository keys, DocumentRepository documents, AppExecutors executors) {
        super(executors);
        this.keys = keys;
        this.documents = documents;
    }

    /**
     * Returns the shown key.
     *
     * @return the shown key
     */
    public LiveData<KeyInfo> key() {
        return key;
    }

    /**
     * Returns an event that fires after the key was deleted.
     *
     * @return fires after the key was deleted
     */
    public LiveData<Event<Boolean>> deleted() {
        return deleted;
    }

    /**
     * @return the armored public key, or {@code null} while loading
     */
    String publicArmored() {
        return publicArmored;
    }

    /**
     * Loads a key (only once per fingerprint, also across rotation).
     *
     * @param fp fingerprint
     */
    void load(String fp) {
        if (fp.equals(fingerprint) && key.getValue() != null) return;
        fingerprint = fp;
        launch(() -> {
            KeyInfo info = keys.info(fp);
            publicArmored = keys.exportPublicArmored(fp);
            return info;
        }, key::setValue);
    }

    /**
     * @param uri document to write the armored public key to
     */
    void savePublic(Uri uri) {
        String fp = fingerprint;
        launch(() -> {
            write(uri, keys.exportPublicArmored(fp));
            return uri;
        }, u -> message(R.string.saved_public));
    }

    /**
     * @param uri document to write the (passphrase protected) private key backup to
     */
    void backupSecret(Uri uri) {
        String fp = fingerprint;
        launch(() -> {
            write(uri, keys.exportSecretArmored(fp));
            return uri;
        }, u -> message(R.string.saved_backup));
    }

    /** Deletes the key from the keyring. */
    void delete() {
        String fp = fingerprint;
        launch(() -> {
            keys.delete(fp);
            return true;
        }, ok -> deleted.setValue(new Event<>(true)));
    }

    /**
     * @param uri  target document
     * @param text ASCII text to write
     * @throws IOException      on write errors
     * @throws PgpUserException if the document can't be opened
     */
    private void write(Uri uri, String text) throws IOException, PgpUserException {
        try (OutputStream out = documents.create(uri)) {
            out.write(text.getBytes(StandardCharsets.US_ASCII));
        }
    }
}
