package com.aztec.pgpforandroid;

import android.app.Application;
import android.content.Context;

import com.aztec.pgpforandroid.crypto.KeyRepository;
import com.aztec.pgpforandroid.crypto.PgpOperations;
import com.aztec.pgpforandroid.ui.file.FileViewModel;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Application singletons: the keyring, the crypto operations and a background executor. */
public class PgpApp extends Application {

    private KeyRepository keyRepository;
    private PgpOperations operations;
    private ExecutorService executor;

    @Override
    public void onCreate() {
        super.onCreate();
        keyRepository = new KeyRepository(new File(getFilesDir(), "keyring"));
        operations = new PgpOperations(keyRepository);
        executor = Executors.newFixedThreadPool(2);
        executor.execute(() -> FileViewModel.cleanTempFiles(getCacheDir()));
    }

    public static PgpApp get(Context context) {
        return (PgpApp) context.getApplicationContext();
    }

    public KeyRepository keys() {
        return keyRepository;
    }

    public PgpOperations pgp() {
        return operations;
    }

    public ExecutorService executor() {
        return executor;
    }
}
