package com.aztec.pgpforandroid.ui.keys;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.crypto.KeyType;
import com.aztec.pgpforandroid.crypto.PgpKeys;
import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import org.bouncycastle.openpgp.PGPSecretKeyRing;

import java.util.Arrays;

/** Generates keys in the background; survives rotation while RSA generation is running. */
public class CreateKeyViewModel extends TaskViewModel {

    private final MutableLiveData<Event<String>> created = new MutableLiveData<>();
    KeyType type = KeyType.ED25519;
    long validitySeconds = 0;

    public CreateKeyViewModel(@NonNull Application application) {
        super(application);
    }

    /** Fingerprint of the new key. */
    public LiveData<Event<String>> created() {
        return created;
    }

    public void generate(String name, String email, char[] passphrase) {
        String userId = KeyInfo.buildUserId(name, email);
        KeyType keyType = type;
        long validity = validitySeconds;
        launch(() -> {
            try {
                PGPSecretKeyRing ring = PgpKeys.generate(userId, passphrase, keyType, validity);
                return app().keys().addKeyPair(ring);
            } finally {
                Arrays.fill(passphrase, '\0');
            }
        }, fp -> created.setValue(new Event<>(fp)));
    }
}
