package com.aztec.pgpforandroid.ui.common;

/** LiveData wrapper for one-shot events (messages, navigation) that must not replay on rotation. */
public final class Event<T> {

    private final T content;
    private boolean handled;

    public Event(T content) {
        this.content = content;
    }

    /** Returns the content once, {@code null} afterwards. */
    public T consume() {
        if (handled) return null;
        handled = true;
        return content;
    }

    public T peek() {
        return content;
    }
}
