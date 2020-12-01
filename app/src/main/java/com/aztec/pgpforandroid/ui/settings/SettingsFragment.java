package com.aztec.pgpforandroid.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.SpinnerAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;

import com.aztec.pgpforandroid.R;

import java.util.Arrays;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 26.08.2020
 * Fragment for the settings
 */

public class SettingsFragment extends Fragment {

    private SettingsViewModel mViewModel;
    private MenuItem copyClip;
    private MenuItem settingsIcon;
    private Spinner spinnerLanguages;

    public static SettingsFragment newInstance() {
        return new SettingsFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View root = inflater.inflate(R.layout.fragment_settings, container, false);

        spinnerLanguages = root.findViewById(R.id.spinner_settings);
        fillSpinner(spinnerLanguages);


        setHasOptionsMenu(true);

        return root;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(SettingsViewModel.class);
        // TODO: Use the ViewModel
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.fragments_main, menu);
        copyClip = menu.findItem(R.id.toolbar_copy);
        settingsIcon = menu.findItem(R.id.toolbar_settings);
        settingsIcon.setVisible(false);
        copyClip.setVisible(false);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {

            case R.id.toolbar_copy:

            case R.id.toolbar_settings:

            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Fills Spinner with Data
     */
    private void fillSpinner(Spinner spinner) {

            String[] keyData = {"English"};

            Vector<String> keys = new Vector<>(Arrays.asList(keyData));

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            spinner.setAdapter(adapterKeySelect);
    }
}