package com.example.pgpforandroid.ui.encrypt;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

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
 * @date 02.07.2020
 * @description Fragment zur Verschlüsselung, Entschlüsselung und Signierung von Nachrichten und Dateien.
 */

public class EncryptFragment extends Fragment {

    private EncryptViewModel encryptViewModel;
    private Button buttonEncrypt;
    private Button buttonFile;
    private Button buttonSign;
    private TextView textView;


    public View onCreateView(@NonNull LayoutInflater inflater,
                             final ViewGroup container, Bundle savedInstanceState) {
        encryptViewModel =
                ViewModelProviders.of(this).get(EncryptViewModel.class);
        View root = inflater.inflate(R.layout.fragment_encrypt, container, false);

        textView = root.findViewById(R.id.pgpTools);
        buttonEncrypt = root.findViewById(R.id.buttonEncText);
        buttonFile = root.findViewById(R.id.buttonEncFile);
        buttonSign = root.findViewById(R.id.buttonEncSign);

        encryptViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {

            }
        });

        // Button zur Verschlüsselung/Entschlüsselung von Nachrichten
        buttonEncrypt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);


            }
        });

        // Button zur Verschlüsselung/Entschlüsselung von Dateien
        buttonFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);


            }
        });

        // Button zur Signierung von Nachrichten und Dateien
        buttonSign.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);


            }
        });



        return root;
    }
}