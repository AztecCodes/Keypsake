package com.aztec.pgpforandroid.ui.common;

import android.content.Context;
import android.net.Uri;
import android.view.View;

import androidx.annotation.Nullable;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.databinding.ViewFilePickerBinding;

/** A file chosen through the system file picker. */
public final class PickedFile {

    public final Uri uri;
    public final String name;
    public final String size;

    public PickedFile(Context context, Uri uri) {
        this.uri = uri;
        this.name = UiUtils.fileName(context, uri);
        this.size = UiUtils.fileSize(context, uri);
    }

    public static void bind(ViewFilePickerBinding b, @Nullable PickedFile f) {
        if (f == null) {
            b.fileName.setText(R.string.file_none);
            b.fileSize.setVisibility(View.GONE);
        } else {
            b.fileName.setText(f.name);
            b.fileSize.setText(f.size);
            b.fileSize.setVisibility(f.size.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }
}
