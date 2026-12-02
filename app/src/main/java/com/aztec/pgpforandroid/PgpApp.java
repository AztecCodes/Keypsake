package com.aztec.pgpforandroid;

import android.app.Application;
import android.content.Context;

import com.aztec.pgpforandroid.di.AppContainer;

/** Application entry point: builds the {@link AppContainer} and applies the saved theme. */
public class PgpApp extends Application {

    private AppContainer container;

    /** Creates the dependency container, applies the theme and removes stale temp files. */
    @Override
    public void onCreate() {
        super.onCreate();
        container = new AppContainer(this);
        container.settings.applyTheme();
        container.executors.background().execute(container.documents::clearTempFiles);
    }

    /**
     * @return the app's dependency container
     */
    public AppContainer container() {
        return container;
    }

    /**
     * @param context any context of this app
     * @return the dependency container
     */
    public static AppContainer container(Context context) {
        return ((PgpApp) context.getApplicationContext()).container();
    }
}
