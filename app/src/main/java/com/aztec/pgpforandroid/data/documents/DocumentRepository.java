/*
 * Keypsake – OpenPGP for Android
 * Copyright (C) 2020-2026 AztecCodes
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. It is distributed WITHOUT ANY WARRANTY; see the
 * LICENSE file for details.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.aztec.pgpforandroid.data.documents;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import com.aztec.pgpforandroid.domain.crypto.Armor;
import com.aztec.pgpforandroid.domain.model.PgpError;
import com.aztec.pgpforandroid.domain.model.PgpUserException;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/**
 * Access to user documents through the Storage Access Framework (no storage permission needed,
 * works with scoped storage and cloud providers), plus private temporary files.
 */
public final class DocumentRepository {

    private static final int BUFFER = 64 * 1024;

    private final ContentResolver resolver;
    private final File tempDir;

    /**
     * Creates a new {@code DocumentRepository}.
     *
     * @param context any context (the application context is used)
     */
    public DocumentRepository(Context context) {
        Context app = context.getApplicationContext();
        this.resolver = app.getContentResolver();
        this.tempDir = new File(app.getCacheDir(), "decrypted");
    }

    /**
     * Queries name and size of a document. Cheap, may be called on the main thread.
     *
     * @param uri content URI from the picker
     * @return the document's info (falls back to the last path segment as name)
     */
    public DocumentInfo describe(Uri uri) {
        String name = null;
        long size = -1;
        try (Cursor c = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                null, null, null)) {
            if (c != null && c.moveToFirst()) {
                if (!c.isNull(0)) name = c.getString(0);
                if (!c.isNull(1)) size = c.getLong(1);
            }
        } catch (RuntimeException ignored) {
            // provider without these columns: use fallbacks
        }
        if (name == null) {
            String last = uri.getLastPathSegment();
            name = last != null ? last : "file";
        }
        if (size < 0 && "file".equals(uri.getScheme()) && uri.getPath() != null) {
            size = new File(uri.getPath()).length();
        }
        return new DocumentInfo(uri, name, size);
    }

    /**
     * Opens a document for reading.
     *
     * @param uri document to read
     * @return buffered input stream (caller closes it)
     * @throws IOException      on errors
     * @throws PgpUserException {@link PgpError#CANNOT_OPEN_FILE}
     */
    public InputStream open(Uri uri) throws IOException, PgpUserException {
        InputStream in = resolver.openInputStream(uri);
        if (in == null) throw new PgpUserException(PgpError.CANNOT_OPEN_FILE);
        return new BufferedInputStream(in, BUFFER);
    }

    /**
     * Opens a document for writing.
     *
     * @param uri document to (over)write, truncated first
     * @return buffered output stream (caller closes it)
     * @throws IOException      on errors
     * @throws PgpUserException {@link PgpError#CANNOT_WRITE_FILE}
     */
    public OutputStream create(Uri uri) throws IOException, PgpUserException {
        OutputStream out = resolver.openOutputStream(uri, "wt");
        if (out == null) throw new PgpUserException(PgpError.CANNOT_WRITE_FILE);
        return new BufferedOutputStream(out, BUFFER);
    }

    /**
     * Reads the beginning of a document, e.g. to detect what kind of OpenPGP data it is.
     *
     * @param uri      document to read
     * @param maxBytes maximum number of bytes
     * @return up to {@code maxBytes} bytes (fewer if the document is shorter)
     * @throws IOException      on read errors
     * @throws PgpUserException {@link PgpError#CANNOT_OPEN_FILE}
     */
    public byte[] readHead(Uri uri, int maxBytes) throws IOException, PgpUserException {
        try (InputStream in = open(uri)) {
            byte[] buf = new byte[maxBytes];
            int len = 0;
            int n;
            while (len < maxBytes && (n = in.read(buf, len, maxBytes - len)) != -1) len += n;
            return len == maxBytes ? buf : Arrays.copyOf(buf, len);
        }
    }

    /**
     * Removes a document created for output when the operation failed. Best effort.
     *
     * @param uri document to delete
     */
    public void deleteQuietly(Uri uri) {
        try {
            if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
                //noinspection ResultOfMethodCallIgnored
                new File(uri.getPath()).delete();
            } else {
                DocumentsContract.deleteDocument(resolver, uri);
            }
        } catch (Exception ignored) {
            // best effort
        }
    }

    /**
     * Returns a new empty file in the app's private cache.
     *
     * @return a new empty file in the app's private cache
     * @throws IOException if it can't be created
     */
    public File newTempFile() throws IOException {
        //noinspection ResultOfMethodCallIgnored
        tempDir.mkdirs();
        return File.createTempFile("plain", ".tmp", tempDir);
    }

    /**
     * Copies a private file to a document.
     *
     * @param source private file
     * @param target document chosen by the user
     * @throws IOException      on errors
     * @throws PgpUserException {@link PgpError#CANNOT_WRITE_FILE}
     */
    public void copy(File source, Uri target) throws IOException, PgpUserException {
        try (InputStream in = new FileInputStream(source); OutputStream out = create(target)) {
            Armor.copy(in, out);
        }
    }

    /**
     * Returns {@code true} if no private temporary files exist.
     *
     * @return {@code true} if no private temporary files exist
     */
    public boolean hasNoTempFiles() {
        File[] files = tempDir.listFiles();
        return files == null || files.length == 0;
    }

    /** Deletes all private temporary files (e.g. leftovers after the app was killed). */
    public void clearTempFiles() {
        File[] files = tempDir.listFiles();
        if (files == null) return;
        for (File f : files) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }
}
