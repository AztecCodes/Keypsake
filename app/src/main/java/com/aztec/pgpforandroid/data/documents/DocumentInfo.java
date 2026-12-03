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
