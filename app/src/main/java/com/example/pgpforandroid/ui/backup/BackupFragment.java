package com.example.pgpforandroid.ui.backup;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;

import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.example.pgpforandroid.R;

import java.io.IOException;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Erstellung von Backups
 */
public class BackupFragment extends Fragment {

    private BackupViewModel backupViewModel;
    private TextView textView;

    private Spinner backupSpinner;
    private Vector<String> keys;
    private KeyStore keyStore;

    private PGPLib lib;
    private PGPLib libDec;

    private Button encButton;
    private Button decButton;

    private String encString;
    private String decString;
    private String part2;

    private View root;
    private String[] keyData;
    private EditText toEncrypt;
    private EditText passwordField;


    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        backupViewModel =
                ViewModelProviders.of(this).get(BackupViewModel.class);
        View root = inflater.inflate(R.layout.fragment_backup, container, false);
        textView = root.findViewById(R.id.backupTitle);

        try {
            keyStore = new KeyStore(getActivity().getCacheDir() +"pgp.keystore", "123");
        } catch (IOException e) {
            e.printStackTrace();
        } catch (PGPException e) {
            e.printStackTrace();
        }

        backupSpinner = root.findViewById(R.id.backupSpinner);
        fillSpinner();

        return root;
    }

    //Füllt den Spinner mit Schlüsselwerten
    private void fillSpinner() {

        keys = new Vector<String>();

        //Überprüft ob KeyFile leer ist
        if(keyStore.getUserIds() != null) {
            keyData = keyStore.getUserIds();

            for (int i = 0; i < keyStore.getUserIds().length; i++) {
                keys.add(keyData[i]);

            }

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<String>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            backupSpinner.setAdapter(adapterKeySelect);
        }
    }
}