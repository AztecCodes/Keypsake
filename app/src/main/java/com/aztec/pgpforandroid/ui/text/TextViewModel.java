package com.aztec.pgpforandroid.ui.text;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.crypto.PgpOperations;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.Output;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.util.Arrays;
import java.util.Collections;

public class TextViewModel extends TaskViewModel {

    private final MutableLiveData<Output> output = new MutableLiveData<>();
    private final MutableLiveData<Event<KeyInfo>> passphraseNeeded = new MutableLiveData<>();
    String recipient;
    String signer;

    public TextViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Output> output() {
        return output;
    }

    /** Key whose passphrase must be asked for before decrypting. */
    public LiveData<Event<KeyInfo>> passphraseNeeded() {
        return passphraseNeeded;
    }

    void clearOutput() {
        output.setValue(null);
    }

    void encrypt(String text, char[] signerPassphrase) {
        String to = recipient;
        String from = signerPassphrase != null ? signer : null;
        launch(() -> {
            try {
                PgpOperations.Signer s = from != null ? app().pgp().unlockSigner(from, signerPassphrase) : null;
                return app().pgp().encryptText(text, Collections.singletonList(to), s);
            } finally {
                if (signerPassphrase != null) Arrays.fill(signerPassphrase, '\0');
            }
        }, armored -> output.setValue(new Output(armored, false, null)));
    }

    /** Step 1 of decryption: find out which key (passphrase) is needed. */
    void prepareDecrypt(String text) {
        launch(() -> app().keys().info(app().pgp().findDecryptionKey(text)),
                key -> passphraseNeeded.setValue(new Event<>(key)));
    }

    void decrypt(String text, char[] passphrase) {
        launch(() -> {
            try {
                return app().pgp().decryptText(text, passphrase);
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, r -> output.setValue(new Output(r.text, true, r.signature)));
    }
}
