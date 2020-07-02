package com.example.pgpforandroid.ui.file;

import androidx.lifecycle.ViewModelProviders;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.example.pgpforandroid.R;

import java.io.IOException;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Verschlüsselung und Entschlüsselung von Dateien.
 */

public class FileFragment extends Fragment {

    private FileViewModel mViewModel;
    private Spinner keySelect;
    private Vector<String> keys;
    private KeyStore keyStore;

    private View root;
    private String[] keyData;


    public static FileFragment newInstance() {
        return new FileFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,

                             @Nullable Bundle savedInstanceState) {
                View root = inflater.inflate(R.layout.fragment_file, container, false);

        keySelect = (Spinner) root.findViewById(R.id.fileKeySpinner);

        return root;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(FileViewModel.class);
        // TODO: Use the ViewModel
        fillSpinner();
    }

    //Füllt den Spinner mit Schlüsselwerten
    private void fillSpinner() {

        try {
            keyStore = new KeyStore(getActivity().getCacheDir() +"pgp.keystore", "123");
        } catch (IOException e) {
            e.printStackTrace();
        } catch (PGPException e) {
            e.printStackTrace();
        }

        keys = new Vector<String>();

        //Überprüft ob KeyFile leer ist
        if(keyStore.getUserIds() != null) {
            keyData = keyStore.getUserIds();

            for (int i = 0; i < keyStore.getUserIds().length; i++) {
                keys.add(keyData[i]);

            }

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<String>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            keySelect.setAdapter(adapterKeySelect);
        }
    }

}