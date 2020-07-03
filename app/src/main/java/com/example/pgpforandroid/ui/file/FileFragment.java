package com.example.pgpforandroid.ui.file;

import androidx.lifecycle.ViewModelProviders;

import android.content.Intent;
import android.net.Uri;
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

import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.example.pgpforandroid.R;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Verschlüsselung und Entschlüsselung von Dateien.
 */

public class FileFragment extends Fragment {

    private Spinner keySelect;
    private KeyStore keyStore;
    private final int REQUEST_CODE = 1;
    private File selectedFile;
    private String folderPath;

    private View root;

    private PGPLib lib;
    private PGPLib libDec;

    private Button encButton;
    private Button decButton;
    private Button expButton;


    private String encString;
    private String decString;
    private String part2;

    private EditText toEncrypt;

    public FileFragment() {
    }


    public static FileFragment newInstance() {
        return new FileFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,

                             @Nullable Bundle savedInstanceState) {
                View root = inflater.inflate(R.layout.fragment_file, container, false);


        try {
            keyStore = new KeyStore(getActivity().getCacheDir() +"pgp.keystore", "123");
        } catch (IOException | PGPException e) {
            e.printStackTrace();
        }


        keySelect = root.findViewById(R.id.fileKeySpinner);
        encButton = root.findViewById(R.id.fileButtonEnc);
        decButton = root.findViewById(R.id.fileButtenDec);
        expButton = root.findViewById(R.id.fileExplorer);


        //toEncrypt = (EditText) root.findViewById(R.id.textTextfield);
        EditText passwordField = root.findViewById(R.id.filePassword);

        return root;
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Uri uri = data.getData();
        folderPath = uri.getPath();
       System.out.println(folderPath);
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        FileViewModel mViewModel = ViewModelProviders.of(this).get(FileViewModel.class);

        fillSpinner();

        // Button zur Verschlüsselung von Dateien
        encButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String string =   keySelect.getSelectedItem().toString();
                String[] parts = string.split("<");
                String part2 = parts[1]; // 034556
                part2 = part2.substring(0, part2.length() -1);
                lib = new PGPLib();

                try {
                   lib.encryptFile(folderPath,keyStore, part2, folderPath + ".pgp", false, false );
                    Toast.makeText(getActivity(), "Encryption successful", Toast.LENGTH_SHORT).show();

                } catch (PGPException | IOException e) {
                    Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                    e.printStackTrace();
                }


            }
        });

        // Öffnet File Explorer
        expButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQUEST_CODE);

            }
        });

        // Button zur Entschlüsselung von Dateien
        decButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String string =   keySelect.getSelectedItem().toString();
                String[] parts = string.split("<");
                String part2 = parts[1]; // 034556
                part2 = part2.substring(0, part2.length() -1);
                lib = new PGPLib();

                /*
                try {
                   // lib.decryptFile(folderPath, keyStore, part2, folderPath + ".pgp", false, false);
                    Toast.makeText(getActivity(), "Encryption successful", Toast.LENGTH_SHORT).show();

                } catch (PGPException e) {
                    Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                    e.printStackTrace();
                } catch (IOException e) {
                    Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                    e.printStackTrace();
                } */


            }
        });

    }





    //Füllt den Spinner mit Schlüsselwerten
    private void fillSpinner() {

        //Überprüft ob KeyFile leer ist
        if(keyStore.getUserIds() != null) {
            String[] keyData = keyStore.getUserIds();

            Vector<String> keys = new Vector<>(Arrays.asList(keyData).subList(0, keyStore.getUserIds().length));

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            keySelect.setAdapter(adapterKeySelect);
        }
    }

}