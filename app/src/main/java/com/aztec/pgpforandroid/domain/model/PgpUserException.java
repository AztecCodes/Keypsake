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
package com.aztec.pgpforandroid.domain.model;

import java.util.Arrays;

/**
 * An expected failure that should be shown to the user, e.g. a wrong passphrase or a message for
 * which no key is available. Carries a {@link PgpError} so the UI can show a translated text.
 */
public class PgpUserException extends Exception {

    private final PgpError error;
    private final Object[] args;

    /**
     * Creates the exception.
     *
     * @param error the reason
     * @param args  arguments for the reason's message placeholders
     */
    public PgpUserException(PgpError error, Object... args) {
        super(error.format(args));
        this.error = error;
        this.args = args.clone();
    }

    /**
     * Creates the exception with an underlying cause.
     *
     * @param error the reason
     * @param cause the low-level exception that caused it
     * @param args  arguments for the reason's message placeholders
     */
    public PgpUserException(PgpError error, Throwable cause, Object... args) {
        super(error.format(args), cause);
        this.error = error;
        this.args = args.clone();
    }

    /**
     * Returns the reason of the failure.
     *
     * @return the reason of the failure
     */
    public PgpError getError() {
        return error;
    }

    /**
     * Returns a copy of the message arguments.
     *
     * @return a copy of the message arguments
     */
    public Object[] getArgs() {
        return Arrays.copyOf(args, args.length);
    }
}
