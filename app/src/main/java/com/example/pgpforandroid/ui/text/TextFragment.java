package com.example.pgpforandroid.ui.text;

import androidx.lifecycle.ViewModelProviders;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.example.pgpforandroid.R;

import java.io.IOException;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Verschlüsselung und Entschlüsselung von Nachrichten.
 */

public class TextFragment extends Fragment {

    private TextViewModel mViewModel;
    private Spinner keySelect;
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



    public static TextFragment newInstance() {
        return new TextFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

       root = inflater.inflate(R.layout.fragment_text, container, false);

        try {
            keyStore = new KeyStore(getActivity().getCacheDir() +"pgp.keystore", "123");
        } catch (IOException e) {
            e.printStackTrace();
        } catch (PGPException e) {
            e.printStackTrace();
        }

        return root;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(TextViewModel.class);
        // TODO: Use the ViewModel
        encButton = (Button) root.findViewById(R.id.buttonTextEncrypt);
        decButton = (Button) root.findViewById(R.id.buttonTextDecrypt);

        toEncrypt = (EditText) root.findViewById(R.id.textTextfield);
        passwordField = (EditText) root.findViewById(R.id.encTextPassw);


        fillSpinner();





        // Button zur Verschlüsselung von Nachrichten
        encButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String string =   keySelect.getSelectedItem().toString();
                String[] parts = string.split("<");
                String part2 = parts[1]; // 034556
                part2 = part2.substring(0, part2.length() -1);
                lib = new PGPLib();

                    try {
                    encString = lib.encryptString(toEncrypt.getText().toString(), keyStore, part2);
                        Toast.makeText(getActivity(), "Encryption successful", Toast.LENGTH_SHORT).show();
                        toEncrypt.setText(encString);


                    } catch (PGPException e) {
                        Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                } catch (IOException e) {
                        Toast.makeText(getActivity(), "Decryption failed", Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                }


            }
        });

        // Button zur Entschlüsselung von Nachrichten
        decButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String stringy =   keySelect.getSelectedItem().toString();
                String[] partsY = stringy.split("<");
               String part3 = partsY[1]; // 034556
                part3 = part3.substring(0, part3.length() -1);
                libDec = new PGPLib();

                String givenPassword = passwordField.getText().toString();

                if(givenPassword.equals(passwordField.getText().toString())) {
                    try {
                        keyStore.exportPrivateKey(getActivity().getCacheDir() + "/decrypt_privatepgp.asc", part3, false);
                        decString = libDec.decryptString(toEncrypt.getText().toString(), getActivity().getCacheDir() + "/decrypt_privatepgp.asc", givenPassword, "UTF-8");
                        Toast.makeText(getActivity(), "Decryption successful", Toast.LENGTH_SHORT).show();
                        toEncrypt.setText(decString);


                    } catch (PGPException e) {
                        Toast.makeText(getActivity(), "Decryption failed", Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                    } catch (IOException e) {
                        Toast.makeText(getActivity(), "Decryption failed", Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                    }

                }

                else{
                    Toast.makeText(getActivity(), "Wrong Password", Toast.LENGTH_SHORT).show();

                }


            }
        });

    }

    //Füllt den Spinner mit Schlüsselwerten
    private void fillSpinner() {



        keySelect = (Spinner) root.findViewById(R.id.textKeySpinner);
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