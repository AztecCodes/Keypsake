package com.aztec.pgpforandroid.ui.common;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.crypto.KeyRepository;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Activity-scoped list of all keys. Shared by every screen so that key pickers update as soon as
 * a key is generated, imported or deleted.
 */
public class KeyringViewModel extends TaskViewModel {

    private final MutableLiveData<List<KeyInfo>> keys = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> imported = new MutableLiveData<>();

    public KeyringViewModel(@NonNull Application application) {
        super(application);
        refresh();
    }

    public LiveData<List<KeyInfo>> keys() {
        return keys;
    }

    /** Fingerprint of the first key of the last successful import (to open it). */
    public LiveData<Event<String>> imported() {
        return imported;
    }

    public void refresh() {
        launch(() -> app().keys().listKeys(), keys::setValue);
    }

    public void importFrom(Callable<InputStream> source) {
        launch(() -> {
            try (InputStream in = source.call()) {
                if (in == null) throw new java.io.IOException("Can't open the file");
                return app().keys().importKeys(in);
            }
        }, this::onImported);
    }

    public void importBytes(byte[] data) {
        importFrom(() -> new ByteArrayInputStream(data));
    }

    private void onImported(KeyRepository.ImportResult r) {
        int n = r.total();
        message(getApplication().getResources().getQuantityString(R.plurals.import_done, n, n));
        List<String> all = new ArrayList<>(r.imported);
        all.addAll(r.updated);
        if (all.size() == 1) imported.setValue(new Event<>(all.get(0)));
        refresh();
    }

    /** Keys usable as encryption recipients. */
    public static List<KeyInfo> encryptionKeys(List<KeyInfo> all) {
        List<KeyInfo> out = new ArrayList<>();
        if (all != null) for (KeyInfo k : all) if (k.canEncrypt) out.add(k);
        return out;
    }

    /** Key pairs usable for signing. */
    public static List<KeyInfo> signingKeys(List<KeyInfo> all) {
        List<KeyInfo> out = new ArrayList<>();
        if (all != null) for (KeyInfo k : all) if (k.canSign) out.add(k);
        return out;
    }
}
