package com.aztec.pgpforandroid.ui.sign;

import android.app.Application;
import android.content.ContentResolver;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.PgpOperations;
import com.aztec.pgpforandroid.crypto.SignatureResult;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.Output;
import com.aztec.pgpforandroid.ui.common.PickedFile;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;
import com.aztec.pgpforandroid.ui.common.UiUtils;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

public class SignViewModel extends TaskViewModel {

    private final MutableLiveData<Output> output = new MutableLiveData<>();
    private final MutableLiveData<PickedFile> dataFile = new MutableLiveData<>();
    private final MutableLiveData<PickedFile> signatureFile = new MutableLiveData<>();
    private final MutableLiveData<SignatureResult> fileSignature = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> pickSignatureOutput = new MutableLiveData<>();

    boolean fileMode;
    String signer;
    char[] pendingPassphrase;

    public SignViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Output> output() {
        return output;
    }

    public LiveData<PickedFile> dataFile() {
        return dataFile;
    }

    public LiveData<PickedFile> signatureFile() {
        return signatureFile;
    }

    public LiveData<SignatureResult> fileSignature() {
        return fileSignature;
    }

    /** Suggested name; the UI should ask where to save the signature. */
    public LiveData<Event<String>> pickSignatureOutput() {
        return pickSignatureOutput;
    }

    /** Checks the passphrase before asking where to save the signature file. */
    void requestFileSignature(char[] passphrase) {
        String fp = signer;
        PickedFile f = dataFile.getValue();
        launch(() -> {
            app().pgp().unlockSigner(fp, passphrase);
            return true;
        }, ok -> {
            pendingPassphrase = passphrase;
            pickSignatureOutput.setValue(new Event<>((f != null ? f.name : "file") + ".asc"));
        }, e -> {
            Arrays.fill(passphrase, '\0');
            message(describe(e));
        });
    }

    void clearOutput() {
        output.setValue(null);
    }

    void setDataFile(PickedFile f) {
        dataFile.setValue(f);
        fileSignature.setValue(null);
    }

    void setSignatureFile(PickedFile f) {
        signatureFile.setValue(f);
        fileSignature.setValue(null);
    }

    void signText(String text, char[] passphrase) {
        String fp = signer;
        launch(() -> {
            try {
                PgpOperations.Signer s = app().pgp().unlockSigner(fp, passphrase);
                return app().pgp().clearSign(text, s);
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, signed -> output.setValue(new Output(signed, false, null)));
    }

    void verifyText(String text) {
        launch(() -> app().pgp().verifyText(text),
                r -> output.setValue(new Output(r.text, false, r.signature)));
    }

    void signFile(ContentResolver resolver, Uri out) {
        PickedFile in = dataFile.getValue();
        char[] pass = pendingPassphrase;
        pendingPassphrase = null;
        String fp = signer;
        if (in == null || pass == null) return;
        launch(() -> {
            try (InputStream is = open(resolver, in.uri); OutputStream os = resolver.openOutputStream(out, "wt")) {
                if (os == null) throw new IOException("Can't write the file");
                PgpOperations.Signer s = app().pgp().unlockSigner(fp, pass);
                app().pgp().signDetached(is, os, s, true);
                return out;
            } catch (Exception e) {
                UiUtils.deleteQuietly(getApplication(), out);
                throw e;
            } finally {
                Arrays.fill(pass, '\0');
            }
        }, u -> message(R.string.sign_signature_saved));
    }

    void cancelPending() {
        if (pendingPassphrase != null) Arrays.fill(pendingPassphrase, '\0');
        pendingPassphrase = null;
    }

    void verifyFile(ContentResolver resolver) {
        PickedFile data = dataFile.getValue();
        PickedFile sig = signatureFile.getValue();
        if (data == null || sig == null) return;
        launch(() -> {
            try (InputStream d = open(resolver, data.uri); InputStream s = open(resolver, sig.uri)) {
                return app().pgp().verifyDetached(d, s);
            }
        }, fileSignature::setValue);
    }

    @Override
    protected void onCleared() {
        cancelPending();
    }

    private static InputStream open(ContentResolver resolver, Uri uri) throws IOException {
        InputStream in = resolver.openInputStream(uri);
        if (in == null) throw new IOException("Can't open the file");
        return new BufferedInputStream(in, 64 * 1024);
    }
}
