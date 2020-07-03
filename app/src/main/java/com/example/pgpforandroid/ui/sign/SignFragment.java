package com.example.pgpforandroid.ui.sign;

import androidx.lifecycle.ViewModelProviders;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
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

    //Variablen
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
    private String pw;
    private EditText one;
    private String editTextInput;
    private Vector<String> keys;
    private PGPLib lib;
    private PGPLib libOne;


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

        signButton.setEnabled(false);
        verifyButton.setEnabled(false);
        signText.setEnabled(false);
        chooseFile.setEnabled(false);

        fillSpinner();

        return root;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(SignViewModel.class);
        // TODO: Use the ViewModel


        // Button schaltet Nachrichtenfeld frei
        textButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                textButton.setEnabled(false);

                signButton.setEnabled(true);
                verifyButton.setEnabled(true);
                signText.setEnabled(true);
                fileButton.setEnabled(true);
                chooseFile.setEnabled(false);

            }
        });

        // Button schaltet Nachrichtenfeld frei
       fileButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fileButton.setEnabled(false);

                textButton.setEnabled(true);
                signButton.setEnabled(true);
                verifyButton.setEnabled(true);
                signText.setEnabled(true);
                chooseFile.setEnabled(true);


            }
        });

        // Button zur Signierung von Nachrichten und Dateien
        signButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPassDialog();
            }
        });
        // Button zur Verifizierung von Nachrichten und Dateien
        verifyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

               if(verifyMessage(keySelect.getSelectedItem().toString())){

                   signText.setText("Successfully verified!");
               }

               else{

                   signText.setText("Verification failed!");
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

    //Erstellt Passwortabfrage
    private void showPassDialog() {
        one = new EditText(getContext());
        AlertDialog dialog = new AlertDialog.Builder(getContext())
                .setTitle("Verify")
                .setMessage("Enter your Password")
                .setView(one)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialogInterface, int i) {
                        String editTextInput = one.getText().toString();
                        Log.d("onclick","editext value is: "+ editTextInput);
                        pw = editTextInput;

                        signText.setText(signMessage(keySelect.getSelectedItem().toString()));

                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();
    }

    //Methode signiert angegebenen String
    private String signMessage(String string) {
        String[] parts = string.split("<");
        String part4 = parts[1]; // 034556
        part4 = part4.substring(0, part4.length() -1);
        lib = new PGPLib();


        try {

            keyStore.exportPrivateKey(getActivity().getCacheDir() + "/sign_privatepgp.asc", part4, false);
            String clearSigned =  lib.clearSignString(signText.getText().toString(), getActivity().getCacheDir() + "/sign_privatepgp.asc", pw,  HashAlgorithm.SHA1);
            Toast.makeText(getActivity(), "Signature successful", Toast.LENGTH_SHORT).show();
            return clearSigned;

        } catch (PGPException e) {
            Toast.makeText(getActivity(), "Signature failed", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            return "ERROR";
        } catch (IOException e) {
            Toast.makeText(getActivity(), "Signature failed", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            return "ERROR";
        }
    }

    //Methode verifiziert angegebenen String
    private boolean verifyMessage(String string) {

        String[] parts = string.split("<");
        String part5 = parts[1]; // 034556
        part5 = part5.substring(0, part5.length() -1);
        libOne = new PGPLib();

        try {

            StringBuffer decryptedMessage = new StringBuffer();

            keyStore.exportPublicKey(getActivity().getCacheDir() + "/verify_publicpgp.asc", part5, false);
            boolean validSignature =  libOne.verifyString(signText.getText().toString(), getActivity().getCacheDir() + "/verify_publicpgp.asc", decryptedMessage);
            Toast.makeText(getActivity(), "Verification successful", Toast.LENGTH_SHORT).show();
            return validSignature;

        } catch (PGPException e) {
            Toast.makeText(getActivity(), "Verification failed", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            return false;
        } catch (IOException e) {
            Toast.makeText(getActivity(), "Verification failed", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            return false;
        }

        catch (NullPointerException e) {
            Toast.makeText(getActivity(), "Verification failed", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            return false;
        }
    }
}