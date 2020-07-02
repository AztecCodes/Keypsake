package com.example.pgpforandroid.ui.keys;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.example.pgpforandroid.R;
import com.example.pgpforandroid.ui.create.CreateFragment;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Übersicht aller Schlüssel
 */


public class KeyFragment extends Fragment {

    private KeyViewModel keyViewModel;
    private ListView listView;
    private Button btnCreate;
    private Button btnImport;
    private KeyFragment keyFrag;

    public View onCreateView(@NonNull LayoutInflater inflater,
                             final ViewGroup container, Bundle savedInstanceState) {
        keyViewModel =
                ViewModelProviders.of(this).get(KeyViewModel.class);
        View root = inflater.inflate(R.layout.fragment_keys, container, false);

        btnCreate = root.findViewById(R.id.newKey);
        btnImport = root.findViewById(R.id.importKey);

        keyViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {

            }
        });

        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);


            }
        });

        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionImportFragment);


            }
        });


        return root;
    }

}