package com.example.pgpforandroid.ui.importkey;

import android.content.Intent;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;

import com.example.pgpforandroid.R;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment zur Importierung von Schlüsselbunden
 */
public class ImportFragment extends Fragment {

    //Variablen
    private Button buttonQR;

    /**
     * Konstruktor
     * @return Instanz
     */
    public static ImportFragment newInstance() {
        return new ImportFragment();
    }

    /**
     * View Listener
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState Instanz
     * @return View
     */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View root = inflater.inflate(R.layout.fragment_import, container, false);

        buttonQR = root.findViewById(R.id.buttonQR);

        return root;
    }

    /*
     * Activity Listener
     * @param savedInstanceState
     */
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        ImportViewModel mViewModel = ViewModelProviders.of(this).get(ImportViewModel.class);

        /*
         * Button zeigt QR-Code an
         */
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

