package com.aztec.pgpforandroid.ui.qr;

import android.app.Application;
import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.qr.KeyQrCodec;
import com.aztec.pgpforandroid.ui.common.TaskViewModel;

import java.util.ArrayList;
import java.util.List;

public class KeyQrViewModel extends TaskViewModel {

    /** Rendered frames plus the key they belong to. */
    public static final class Frames {
        public final KeyInfo key;
        public final List<Bitmap> bitmaps;

        Frames(KeyInfo key, List<Bitmap> bitmaps) {
            this.key = key;
            this.bitmaps = bitmaps;
        }
    }

    private final MutableLiveData<Frames> frames = new MutableLiveData<>();
    int current;
    boolean paused;
    private String fingerprint;

    public KeyQrViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Frames> frames() {
        return frames;
    }

    void load(String fp) {
        if (fp.equals(fingerprint)) return;
        fingerprint = fp;
        launch(() -> {
            KeyInfo info = app().keys().info(fp);
            List<String> texts = KeyQrCodec.encode(app().keys().exportPublicMinimal(fp));
            List<Bitmap> bitmaps = new ArrayList<>(texts.size());
            for (String t : texts) bitmaps.add(QrRenderer.render(t));
            return new Frames(info, bitmaps);
        }, frames::setValue);
    }
}
