package com.aztec.pgpforandroid.crypto;

/**
 * An expected failure whose message is meant to be shown to the user as-is
 * (wrong passphrase, no matching key, corrupted message, ...).
 */
public class PgpUserException extends Exception {

    public PgpUserException(String message) {
        super(message);
    }

    public PgpUserException(String message, Throwable cause) {
        super(message, cause);
    }

    /** Thrown when a secret key could not be unlocked with the given passphrase. */
    public static class WrongPassphrase extends PgpUserException {
        public WrongPassphrase() {
            super("Wrong passphrase");
        }
    }
}
