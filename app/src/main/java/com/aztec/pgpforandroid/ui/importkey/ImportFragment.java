package com.aztec.pgpforandroid.ui.importkey;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.helper.FileChooser;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.stream.Collectors;

import static android.app.Activity.RESULT_OK;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment for the import option of keys
 */
public class ImportFragment extends Fragment {

    //Variablen
    private static final int READ_REQUEST_CODE = 12;
    private Button buttonQR;
    private Button buttonFile;
    private MenuItem copyClip;
    private KeyStore keyStore;
    private InputStream keyStream;
    private Uri selectedFile;
    private BufferedReader brTest;
    private InputStream dataStream;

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
     * @param savedInstanceState Instance
     * @return View
     */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View root = inflater.inflate(R.layout.fragment_import, container, false);

        setHasOptionsMenu(true);

        try
        {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        }

        catch (IOException | PGPException e) {
            e.printStackTrace();
        }

        buttonQR = root.findViewById(R.id.buttonQR);
        buttonFile = root.findViewById(R.id.chooseFile);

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
         * Button generates QR-Code and shows it
         */
        buttonQR.setOnClickListener(new View.OnClickListener() {
            private static final int REQUEST_IMAGE_CAPTURE = 1;

            @Override
            public void onClick(View v) {
                Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);

                if (takePictureIntent.resolveActivity(getActivity().getPackageManager()) != null)
                {
                    startActivityForResult(takePictureIntent, REQUEST_IMAGE_CAPTURE);
                }
            }
        });
        buttonFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performFileSearch();
            }
        });
}

    /**
     * Opens File Explorer and allows the user to select a file
     */
    public void performFileSearch() {
        Intent fileintent = new Intent(Intent.ACTION_GET_CONTENT);
        fileintent.setType("*/*");
        try {
            startActivityForResult(fileintent, READ_REQUEST_CODE);
        } catch (ActivityNotFoundException e) {
            Log.e("tag", "No activity can handle picking a file. Showing alternatives.");
        }
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        // TODO Fix no activity available

        if (data == null)
        return;

        switch (requestCode) {
            case READ_REQUEST_CODE:

                if (resultCode == RESULT_OK)
                {
                     selectedFile = data.getData();

                    try
                    {
                        dataStream = getContext().getContentResolver().openInputStream(data.getData());
                        keyStream = new FileInputStream(FileChooser.getPath(getContext(), selectedFile));
                    }

                    catch (FileNotFoundException e)
                    {
                        Toast.makeText(getActivity(), "File not found", Toast.LENGTH_LONG).show();
                        e.printStackTrace();
                    }

                    try
                    {
                        brTest = new BufferedReader(new FileReader(FileChooser.getPath(getContext(), selectedFile)));
                    }

                    catch (FileNotFoundException e)
                    {
                        e.printStackTrace();
                    }

                    // Converts File to String
                    String text = brTest.lines().collect(Collectors.joining());
                        System.out.println(text);

                        //Imports Public Key
                        if(text.matches(".*PUBLIC KEY.*"))
                        {
                            System.out.println("This is a PUBLIC KEY");

                          //  keyStore.importPublicKey(keyStream);
                            importPubKey(keyStore, dataStream);
                        }

                        //Imports Private Key
                        else if(text.matches(".*PRIVATE KEY.*"))
                        {
                            importPrivKey(keyStore, dataStream);
                            System.out.println("This is a PRIVATE KEY");
                        }

                        //Imports Key Pair
                        else if(text.matches(".*PRIVATE KEY.*") && text.matches(".*PUBLIC KEY.*"))
                        {
                            importKeyPair(keyStore, dataStream);
                            System.out.println("This is a Key Pair");
                        }

                        //If there is no Key Data
                        else{
                            Toast.makeText(getActivity(), "No Key Data found", Toast.LENGTH_SHORT).show();
                        }
                }
        }
    }

    /**
     * Imports Public Key from File
     * @param store General KeyStorage
     * @param data The data to import
     */
    public void importPubKey(KeyStore store, InputStream data){

        try
        {
            store.importPublicKey(data);
            Toast.makeText(getActivity(), "Import successful", Toast.LENGTH_LONG).show();
        }

        catch (IOException e)
        {
            Toast.makeText(getActivity(), "Import failed", Toast.LENGTH_SHORT).show();

            e.printStackTrace();
        }

        catch (PGPException e)
        {
            Toast.makeText(getActivity(), "Import failed", Toast.LENGTH_SHORT).show();

            e.printStackTrace();
        }
    }

    /**
     * Imports Private Key from File
     * @param store General KeyStorage
     * @param data The data to import
     */
    public void importPrivKey(KeyStore store, InputStream data){

        try
        {
            store.importPrivateKey(data);
            Toast.makeText(getActivity(), "Import successful", Toast.LENGTH_LONG).show();

        }

        catch (IOException e)
        {
            Toast.makeText(getActivity(), "Import failed", Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }

        catch (PGPException e)
        {
            Toast.makeText(getActivity(), "Import failed", Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }
    }

    /**
     * Imports Key Pair from File
     * @param store General KeyStorage
     * @param data The data to import
     */
    public void importKeyPair(KeyStore store, InputStream data){

        try
        {
            store.importKeyRing(data);
            Toast.makeText(getActivity(), "Import successful", Toast.LENGTH_LONG).show();

        }

        catch (IOException e)
        {
            Toast.makeText(getActivity(), "Import failed", Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }

        catch (PGPException e)
        {
            Toast.makeText(getActivity(), "Import failed", Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }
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

