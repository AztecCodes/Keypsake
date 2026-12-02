package com.aztec.pgpforandroid.ui.incoming;

import android.app.Activity;
import android.content.Intent;

import androidx.annotation.Nullable;
import androidx.core.util.Consumer;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.ui.common.Event;
import com.aztec.pgpforandroid.ui.common.ViewModels;

/** Lets a screen receive the incoming content meant for it. */
public final class IncomingScreens {

    /** Not instantiable. */
    private IncomingScreens() {
    }

    /**
     * Delivers incoming content whose action belongs to {@code destination} to {@code handler}
     * while the fragment's view exists. Content for other screens is left untouched.
     *
     * @param fragment    the screen
     * @param destination its navigation destination id
     * @param handler     receives the route (on the main thread)
     */
    public static void observe(Fragment fragment, int destination, Consumer<IncomingRoute> handler) {
        IncomingViewModel incoming = ViewModels.shared(fragment, IncomingViewModel.class);
        incoming.content().observe(fragment.getViewLifecycleOwner(), (Event<IncomingRoute> event) -> {
            IncomingRoute route = event.peek();
            if (route.action.destination != destination) return;
            if (event.consume() != null) handler.accept(route);
        });
    }

    /**
     * Returns the "Replace text" action for the result card: hands the result back to the app
     * whose text selection opened us. {@code null} if there is no such caller.
     *
     * @param fragment the screen
     * @return the action, or {@code null}
     */
    @Nullable
    public static Consumer<String> replaceAction(Fragment fragment) {
        IncomingViewModel incoming = ViewModels.shared(fragment, IncomingViewModel.class);
        if (!incoming.returnsResult()) return null;
        return text -> {
            fragment.requireActivity().setResult(Activity.RESULT_OK,
                    new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, text));
            fragment.requireActivity().finish();
        };
    }
}
