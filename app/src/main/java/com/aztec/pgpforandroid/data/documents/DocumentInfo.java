package com.aztec.pgpforandroid.data.documents;

import android.net.Uri;

/** A document chosen through the system file picker. */
public final class DocumentInfo {

    /** Content URI granted by the picker. */
    public final Uri uri;
    /** Display name, e.g. "photo.jpg". */
    public final String name;
    /** Size in bytes, or -1 if unknown. */
    public final long size;

    /**
     * Creates a new {@code DocumentInfo}.
     *
     * @param uri  content URI
     * @param name display name
     * @param size size in bytes or -1
     */
    public DocumentInfo(Uri uri, String name, long size) {
        this.uri = uri;
        this.name = name;
        this.size = size;
    }
}
