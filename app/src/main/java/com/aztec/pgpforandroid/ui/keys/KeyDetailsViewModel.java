package com.aztec.pgpforandroid.ui.keys;

import android.app.Application;
import android.content.ContentResolver;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class KeyDetailsViewModel extends TaskViewModel {

    private final MutableLiveData<KeyInfo> key = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> deleted = new MutableLiveData<>();
    private String fingerprint;
    /** ASCII armored public key, loaded together with the key info. */
    String publicArmored;

    public KeyDetailsViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<KeyInfo> key() {
        return key;
    }

    public LiveData<Event<Boolean>> deleted() {
        return deleted;
    }

    void load(String fp) {
        if (fp.equals(fingerprint) && key.getValue() != null) return;
        fingerprint = fp;
        launch(() -> {
            KeyInfo info = app().keys().info(fp);
            publicArmored = app().keys().exportPublicArmored(fp);
            return info;
        }, key::setValue);
    }

    void savePublic(ContentResolver resolver, Uri uri) {
        String fp = fingerprint;
        launch(() -> {
            write(resolver, uri, app().keys().exportPublicArmored(fp));
            return uri;
        }, u -> message(R.string.saved_public));
    }

    void backupSecret(ContentResolver resolver, Uri uri) {
        String fp = fingerprint;
        launch(() -> {
            write(resolver, uri, app().keys().exportSecretArmored(fp));
            return uri;
        }, u -> message(R.string.saved_backup));
    }

    void delete() {
        String fp = fingerprint;
        launch(() -> {
            app().keys().delete(fp);
            return true;
        }, ok -> deleted.setValue(new Event<>(true)));
    }

    private static void write(ContentResolver resolver, Uri uri, String text) throws IOException {
        try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("Can't write the file");
            out.write(text.getBytes(StandardCharsets.US_ASCII));
        }
    }
}
