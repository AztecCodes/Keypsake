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

import java.util.Locale;

/** File name rules for encrypted, decrypted and exported files. */
public final class FileNames {

    /** Not instantiable. */
    private FileNames() {
    }

    /**
     * Builds the name of an encrypted file.
     *
     * @param originalName name of the plaintext file
     * @param armored      ASCII armored output
     * @return e.g. "report.pdf.pgp" or "report.pdf.asc"
     */
    public static String encryptedName(String originalName, boolean armored) {
        return originalName + (armored ? ".asc" : ".pgp");
    }

    /**
     * Strips .pgp/.gpg/.asc from an encrypted file's name.
     *
     * @param encryptedName name of the encrypted file
     * @return the likely original name, or the name plus ".decrypted"
     */
    public static String decryptedName(String encryptedName) {
        String lower = encryptedName.toLowerCase(Locale.ROOT);
        for (String ext : new String[]{".pgp", ".gpg", ".asc"}) {
            if (lower.endsWith(ext) && encryptedName.length() > ext.length()) {
                return encryptedName.substring(0, encryptedName.length() - ext.length());
            }
        }
        return encryptedName + ".decrypted";
    }

    /**
     * Accepts the file name stored inside a message only if it is a plain file name, so a
     * malicious message can't suggest paths like {@code ../../x}.
     *
     * @param name file name from the message
     * @return the trimmed name, or {@code null} if unsafe or empty
     */
    public static String safeStoredName(String name) {
        if (name == null) return null;
        String n = name.trim();
        if (n.isEmpty() || n.equals("_CONSOLE") || n.contains("/") || n.contains("\\")
                || n.startsWith(".") || n.length() > 200) {
            return null;
        }
        return n;
    }

    /**
     * Makes a string usable as part of a file name.
     *
     * @param s any text, e.g. a user's name
     * @return the text with unusual characters replaced by underscores
     */
    public static String sanitize(String s) {
        return s.replaceAll("[^\\p{L}\\p{N}@._-]+", "_");
    }
}
