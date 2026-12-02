package com.aztec.pgpforandroid.ui;

import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import androidx.lifecycle.ViewModelProvider;

import java.lang.reflect.Field;

import java.util.function.BooleanSupplier;

/** Helpers for Robolectric tests with real background threads. */
public final class TestUtil {

    private TestUtil() {
    }

    /** Runs the main looper until {@code condition} holds (background work posts results to it). */
    public static void waitFor(BooleanSupplier condition, String what) {
        long deadline = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            if (condition.getAsBoolean()) return;
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    /**
     * Robolectric creates a new Application per test, but AndroidX caches the first one in the
     * static AndroidViewModelFactory instance, so later tests' AndroidViewModels would talk to a
     * stale Application (and keyring). A real app process only ever has one Application.
     */
    public static void resetAppState() throws Exception {
        Field instance = ViewModelProvider.AndroidViewModelFactory.class.getDeclaredField("_instance");
        instance.setAccessible(true);
        instance.set(null, null);
    }

    public static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }
}
