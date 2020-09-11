package com.example.pgpforandroid.ui.file;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.didisoft.pgp.KeyPairInformation;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.example.pgpforandroid.R;
import com.example.pgpforandroid.helper.FileChooser;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.Vector;
import java.util.stream.Collectors;

import static android.app.Activity.RESULT_OK;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment to handle files
 */
public class FileFragment extends Fragment {

    //Variablen
    private final int REQUEST_CODE = 1;
    private static final int READ_REQUEST_CODE = 21;
    private Spinner keySelect;
    private KeyStore keyStore;
    private String folderPath;
    private String pw;
    private PGPLib lib;
    private Button encButton;
    private Button decButton;
    private Button expButton;
    private MenuItem copyClip;
    private EditText one;
    private Uri selectedFile;
    private EditText passwordField;

    /**
     * FileFragment
     * @return Instance
     */
    public static FileFragment newInstance() {
        return new FileFragment();
    }

    /**
     * View Create
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState Instanz
     * @return View
     */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,

                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_file, container, false);

        try {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        } catch (IOException | PGPException e) {
            e.printStackTrace();
        }

        keySelect = root.findViewById(R.id.fileKeySpinner);
        encButton = root.findViewById(R.id.fileButtonEnc);
        decButton = root.findViewById(R.id.fileButtenDec);
        expButton = root.findViewById(R.id.fileExplorer);
     //   passwordField = root.findViewById(R.id.filePassword);

        encButton.setEnabled(false);
        decButton.setEnabled(false);


        setHasOptionsMenu(true);


        return root;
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
                navController.navigate(R.id.actionSettingsFile);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Uri uri = data.getData();
        folderPath = uri.getPath();
        System.out.println(folderPath);
    } /*

    /**
     * Activity Listener
     * @param savedInstanceState Instanz
     */
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        FileViewModel mViewModel = ViewModelProviders.of(this).get(FileViewModel.class);

        fillSpinner();

        /*
         * Button zur Verschlüsselung von Dateien
         */
        encButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                String part2 = giveIDSpinner(keySelect);
                lib = new PGPLib();

                try {
                    lib.encryptFile(folderPath, keyStore, part2, folderPath + ".pgp", false, false);
                    Toast.makeText(getActivity(), "Encryption successful", Toast.LENGTH_SHORT).show();

                } catch (PGPException | IOException e) {
                    Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                    e.printStackTrace();
                }
            }
        });

        /*
         * Öffnet File-Explorer
         */
        expButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                // Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                // intent.addCategory(Intent.CATEGORY_OPENABLE);
                // intent.setType("*/*");
                // startActivityForResult(intent, REQUEST_CODE);

                performFileSearch();

            }
        });

        /*
         * Button zur Entschlüsselung von Dateien
         */
        decButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPassDialog();

            }
        });


        /*
         * Checks if selected Key Pair has private Key
         *
         */
        keySelect.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
               checkKeyStatus();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parentView) {
                return;
            }

        });

    }


    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        // TODO Fix no activity available

        if (data == null){
            Toast.makeText(getActivity(), "File Selection Error", Toast.LENGTH_LONG).show();
            return;
        }


        switch (requestCode) {
            case READ_REQUEST_CODE:
                if (resultCode == RESULT_OK) {

                    selectedFile =  data.getData();
                    checkKeyStatus();


                }
        }

    }

    public void performFileSearch() {
        Intent fileintent = new Intent(Intent.ACTION_GET_CONTENT);
        fileintent.setType("*/*");
        try {
            startActivityForResult(fileintent, READ_REQUEST_CODE);
        } catch (ActivityNotFoundException e) {
            Log.e("tag", "No activity can handle picking a file. Showing alternatives.");
        }
    }



    public void checkKeyStatus(){

        KeyPairInformation selectedTemp = keyStore.getKey(giveIDSpinner(keySelect));

        if(selectedTemp.hasPrivateKey()){

            decButton.setEnabled(true);

        }

        else{

            decButton.setEnabled(false);

        }
    }

    public String giveIDSpinner(Spinner selectSpinner){
        String string = selectSpinner.getSelectedItem().toString();
        String[] parts = string.split("<");
        String part2 = parts[1]; // 034556
        part2 = part2.substring(0, part2.length() - 1);

        return part2;
    }


    /**
     * Creates Password Dialogue
     */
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
                        Log.d("onclick", "editext value is: " + editTextInput);
                        pw = editTextInput;

                        String part2 = giveIDSpinner(keySelect);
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
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();
    }


    /**
     * Fills Spinner with Data
     */
    private void fillSpinner() {

        //Überprüft ob KeyFile leer ist
        if (keyStore.getUserIds() != null) {
            String[] keyData = keyStore.getUserIds();

            Vector<String> keys = new Vector<>(Arrays.asList(keyData).subList(0, keyStore.getUserIds().length));

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            keySelect.setAdapter(adapterKeySelect);
            checkKeyStatus();
        }
    }

}