package com.aztec.pgpforandroid.ui.text;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.di.AppExecutors;
import com.aztec.pgpforandroid.domain.crypto.PgpService;
import com.aztec.pgpforandroid.domain.crypto.UnlockedSigningKey;
import com.aztec.pgpforandroid.domain.model.KeyInfo;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.Output;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.util.Arrays;
import java.util.Collections;

/** State and actions of the text encryption screen. */
public class TextViewModel extends TaskViewModel {

    private final PgpService pgp;
    private final KeyRepository keys;
    private final MutableLiveData<Output> output = new MutableLiveData<>();
    private final MutableLiveData<Event<KeyInfo>> passphraseNeeded = new MutableLiveData<>();

    /** Selected recipient fingerprint (form state). */
    String recipient;
    /** Selected signer fingerprint, {@code null} = don't sign (form state). */
    String signer;

    /**
     * Creates the ViewModel with its dependencies (see {@code ViewModels}).
     *
     * @param pgp       OpenPGP operations
     * @param keys      keyring (key lookups for the passphrase dialog)
     * @param executors threads
     */
    public TextViewModel(PgpService pgp, KeyRepository keys, AppExecutors executors) {
        super(executors);
        this.pgp = pgp;
        this.keys = keys;
    }

    /**
     * Returns the result card content.
     *
     * @return the result card content
     */
    public LiveData<Output> output() {
        return output;
    }

    /**
     * Returns the key whose passphrase must be asked for before decrypting.
     *
     * @return key whose passphrase must be asked for before decrypting
     */
    public LiveData<Event<KeyInfo>> passphraseNeeded() {
        return passphraseNeeded;
    }

    /** Hides the result card. */
    void clearOutput() {
        output.setValue(null);
    }

    /**
     * Encrypts text for {@link #recipient}, signed by {@link #signer} if a passphrase is given.
     *
     * @param text             plaintext
     * @param signerPassphrase passphrase of the signer, or {@code null} to not sign; wiped afterwards
     */
    void encrypt(String text, char[] signerPassphrase) {
        String to = recipient;
        String from = signerPassphrase != null ? signer : null;
        launch(() -> {
            try {
                UnlockedSigningKey s = from != null ? pgp.unlockSigner(from, signerPassphrase) : null;
                return pgp.encryptText(text, Collections.singletonList(to), s);
            } finally {
                if (signerPassphrase != null) Arrays.fill(signerPassphrase, '\0');
            }
        }, armored -> output.setValue(new Output(armored, false, null)));
    }

    /**
     * Step 1 of decryption: finds out which key (and therefore passphrase) is needed.
     *
     * @param text the encrypted message
     */
    void prepareDecrypt(String text) {
        launch(() -> keys.info(pgp.findDecryptionKey(text)),
                key -> passphraseNeeded.setValue(new Event<>(key)));
    }

    /**
     * Step 2 of decryption.
     *
     * @param text       the encrypted message
     * @param passphrase passphrase of the matching key; wiped afterwards
     */
    void decrypt(String text, char[] passphrase) {
        launch(() -> {
            try {
                return pgp.decryptText(text, passphrase);
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, r -> output.setValue(new Output(r.text, true, r.signature)));
    }
}
