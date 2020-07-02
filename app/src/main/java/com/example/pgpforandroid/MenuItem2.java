package com.example.pgpforandroid;

import android.view.MenuItem;

public abstract class MenuItem2 implements MenuItem {

    @Override
    public int getItemId() {
        return 0;
    }

    @Override
    public int getGroupId() {
        return 0;
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public MenuItem setOnActionExpandListener(OnActionExpandListener listener) {
        return null;
    }

}