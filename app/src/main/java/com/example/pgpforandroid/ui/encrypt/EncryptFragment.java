package com.example.pgpforandroid.ui.encrypt;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.example.pgpforandroid.R;


/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Verschlüsselungsfragment
 */
public class EncryptFragment extends Fragment {

    private MenuItem copyClip;

    /**
     * Erstellt das Sichtfenster
     *
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState Instanz
     * @return Die View
     */
    public View onCreateView(@NonNull LayoutInflater inflater,
                             final ViewGroup container, Bundle savedInstanceState) {
        EncryptViewModel encryptViewModel = ViewModelProviders.of(this).get(EncryptViewModel.class);
        View root = inflater.inflate(R.layout.fragment_encrypt, container, false);

        setHasOptionsMenu(true);

        Button buttonEncrypt = root.findViewById(R.id.buttonEncText);
        Button buttonFile = root.findViewById(R.id.buttonEncFile);
        Button buttonSign = root.findViewById(R.id.buttonEncSign);

        encryptViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {

            }
        });

        /*
         * Listener für Verschlüsselungsknopf
         */
        buttonEncrypt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionTextFragment);

            }
        });

        /*
         * Listener für File-Knopf
         */
        buttonFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionFileFragment);

            }
        });

        /*
         * Listener für Signierknopf
         */
        buttonSign.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionSignFragment);

            }
        });

        return root;
    }
    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.fragments_main, menu);
        copyClip = menu.findItem(R.id.toolbar_copy);
        copyClip.setVisible(false);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {

            case R.id.toolbar_copy:

            case R.id.toolbar_settings:
                NavController navController = Navigation.findNavController(getView());
                navController.navigate(R.id.actionSettingsEncrypt);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }



}