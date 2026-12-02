package com.aztec.pgpforandroid.ui.common;

/**
 * Wrapper for one-shot events (messages, navigation) sent through LiveData, so they are not
 * delivered again after a configuration change.
 *
 * @param <T> type of the content
 */
public final class Event<T> {

    private final T content;
    private boolean handled;

    /**
     * Creates a new {@code Event}.
     *
     * @param content the event payload
     */
    public Event(T content) {
        this.content = content;
    }

    /**
     * Returns the content the first time, {@code null} afterwards.
     *
     * @return the content the first time, {@code null} afterwards
     */
    public T consume() {
        if (handled) return null;
        handled = true;
        return content;
    }

    /**
     * Returns the content, whether or not it was consumed.
     *
     * @return the content, whether or not it was consumed
     */
    public T peek() {
        return content;
    }
}
