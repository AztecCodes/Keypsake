package com.example.pgpforandroid.ui.sign;

import androidx.lifecycle.ViewModelProviders;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import com.didisoft.pgp.HashAlgorithm;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.example.pgpforandroid.R;

import java.io.IOException;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Signierung von Nachrichten und Dateien.
 */

public class SignFragment extends Fragment {

    private SignViewModel mViewModel;
    private View root;
    private KeyStore keyStore;
    private Button signButton;
    private Button verifyButton;
    private Button textButton;
    private Button fileButton;
    private Button chooseFile;
    private Spinner keySelect;
    private EditText signText;
    private String[] keyData;

    private Vector<String> keys;
    private PGPLib lib;

    public static SignFragment newInstance() {
        return new SignFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
                root = inflater.inflate(R.layout.fragment_sign, container, false);

        try {
            keyStore = new KeyStore(getActivity().getCacheDir() +"pgp.keystore", "123");
        } catch (IOException e) {
            e.printStackTrace();
        } catch (PGPException e) {
            e.printStackTrace();
        }


        signButton = root.findViewById(R.id.buttonSignSign);
        verifyButton = root.findViewById(R.id.buttonSignVerify);

        fileButton = root.findViewById(R.id.buttonSignFile);
        textButton = root.findViewById(R.id.buttonSignText);
        chooseFile = root.findViewById(R.id.signExplorer);

        signText = root.findViewById(R.id.signTextField);

        keySelect = root.findViewById(R.id.signSpinnerKey);


        fillSpinner();

        return root;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(SignViewModel.class);
        // TODO: Use the ViewModel


        // Button zur Signierung von Nachrichten
        signButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String string =   keySelect.getSelectedItem().toString();
                String[] parts = string.split("<");
                String part4 = parts[1]; // 034556
                part4 = part4.substring(0, part4.length() -1);
                lib = new PGPLib();


                try {

                    keyStore.exportPrivateKey(getActivity().getCacheDir() + "/sign_privatepgp.asc", part4, false);
                    String clearSigned =  lib.clearSignString(signText.getText().toString(), getActivity().getCacheDir() + "/decrypt_privatepgp.asc", "123",  HashAlgorithm.SHA1);
                    Toast.makeText(getActivity(), "Encryption successful", Toast.LENGTH_SHORT).show();
                    signText.setText(clearSigned);

                } catch (PGPException e) {
                    Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                    e.printStackTrace();
                } catch (IOException e) {
                    Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                    e.printStackTrace();
                }


            }
        });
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

            keySelect.setAdapter(adapterKeySelect);
        }
    }


}