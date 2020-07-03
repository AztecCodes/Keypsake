package com.example.pgpforandroid.ui.importkey;

import androidx.lifecycle.ViewModelProviders;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.provider.MediaStore;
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


        // Button zur Verschlüsselung von Nachrichten
        buttonQR.setOnClickListener(new View.OnClickListener() {
            private static final int REQUEST_IMAGE_CAPTURE = 1;

            @Override
            public void onClick(View v) {
                Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                if (takePictureIntent.resolveActivity(getActivity().getPackageManager()) != null) {
                    startActivityForResult(takePictureIntent, REQUEST_IMAGE_CAPTURE);
                }
            }
        });

    }

}

