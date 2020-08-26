package com.example.pgpforandroid.ui.importkey;

import android.content.Intent;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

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
    private MenuItem copyClip;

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

        setHasOptionsMenu(true);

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

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.fragments_main, menu);
        copyClip = menu.findItem(R.id.toolbar_copy);
        copyClip.setVisible(false);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {

            case R.id.toolbar_copy:

            case R.id.toolbar_settings:
                NavController navController = Navigation.findNavController(getView());
                navController.navigate(R.id.actionSettingsImport);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }

}

