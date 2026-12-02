package com.aztec.pgpforandroid.ui.common;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.core.util.Consumer;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.PgpUserException;

import java.util.concurrent.Callable;

/**
 * Base ViewModel that runs crypto work on a background thread (never on the UI thread) and keeps
 * results across configuration changes.
 */
public abstract class TaskViewModel extends AndroidViewModel {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private int running;

    protected TaskViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Boolean> busy() {
        return busy;
    }

    /** One-shot user messages (snackbars). */
    public LiveData<Event<String>> messages() {
        return messages;
    }

    protected PgpApp app() {
        return getApplication();
    }

    protected void message(String text) {
        messages.setValue(new Event<>(text));
    }

    protected void message(int resId, Object... args) {
        message(getApplication().getString(resId, args));
    }

    /** Runs {@code work} in the background; {@code onSuccess} runs on the main thread. */
    protected <T> void launch(Callable<T> work, Consumer<T> onSuccess) {
        launch(work, onSuccess, null);
    }

    protected <T> void launch(Callable<T> work, Consumer<T> onSuccess, Consumer<Exception> onError) {
        running++;
        busy.setValue(true);
        app().executor().execute(() -> {
            try {
                T result = work.call();
                MAIN.post(() -> {
                    done();
                    if (onSuccess != null) onSuccess.accept(result);
                });
            } catch (Exception e) {
                MAIN.post(() -> {
                    done();
                    if (onError != null) {
                        onError.accept(e);
                    } else {
                        message(describe(e));
                    }
                });
            }
        });
    }

    private void done() {
        running = Math.max(0, running - 1);
        busy.setValue(running > 0);
    }

    /** User-facing text for an exception. */
    protected String describe(Exception e) {
        if (e instanceof PgpUserException) return e.getMessage();
        String msg = e.getMessage();
        return getApplication().getString(R.string.error_generic,
                msg != null ? msg : e.getClass().getSimpleName());
    }
}
