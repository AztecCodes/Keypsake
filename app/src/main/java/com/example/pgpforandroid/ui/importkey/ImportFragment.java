package com.example.pgpforandroid.ui.importkey;

import androidx.lifecycle.ViewModelProviders;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.example.pgpforandroid.R;

import java.io.IOException;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Importierung von Schlüsselbunden.
 */
public class ImportFragment extends Fragment {

    private ImportViewModel mViewModel;
    private Button buttonQR;

    public static ImportFragment newInstance() {
        return new ImportFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

                View root = inflater.inflate(R.layout.fragment_import, container, false);

        buttonQR = root.findViewById(R.id.buttonQR);

        return root;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(ImportViewModel.class);
        // TODO: Use the ViewModel



/*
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
        });*/
    }

}