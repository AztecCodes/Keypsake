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

import org.bouncycastle.bcpg.sig.RevocationReasonTags;

/** Why a key is revoked; stored in the revocation signature so others can see it. */
public enum RevocationReason {
    /** The private key was lost, stolen or exposed: older signatures can't be trusted either. */
    COMPROMISED(RevocationReasonTags.KEY_COMPROMISED),
    /** The key was replaced by a new one. */
    SUPERSEDED(RevocationReasonTags.KEY_SUPERSEDED),
    /** The key is simply no longer used. */
    RETIRED(RevocationReasonTags.KEY_RETIRED);

    /** OpenPGP reason code (RFC 4880, section 5.2.3.23). */
    public final byte code;

    /**
     * @param code OpenPGP reason code
     */
    RevocationReason(byte code) {
        this.code = code;
    }
}
