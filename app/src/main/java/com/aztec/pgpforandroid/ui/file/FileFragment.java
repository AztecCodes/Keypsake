package com.aztec.pgpforandroid.ui.file;

import android.Manifest;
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
import android.widget.TextView;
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
import com.didisoft.pgp.exceptions.NoPrivateKeyFoundException;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.helper.FileChooser;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment to handle files
 */
public class FileFragment extends Fragment{


    //Variablen
    private final int REQUEST_CODE = 1;
    private static final int READ_REQUEST_CODE = 21;
    private static final int REQUEST_DIRECTORY = 15;
    private static final int FILE_REQUEST_CODE =  22;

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
    private TextView mDirectoryTextView;
    private InputStream fileStream;
    private InputStream keyStream;
    private String selectedFilePath;

    private static final int REQUEST_EXTERNAL_STORAGE = 1;
    private static String[] PERMISSIONS_STORAGE = {
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
    };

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

        keySelect = root.findViewById(R.id.fileKeySpinner);
        encButton = root.findViewById(R.id.fileButtonEnc);
        decButton = root.findViewById(R.id.fileButtenDec);
        expButton = root.findViewById(R.id.fileExplorer);

        mDirectoryTextView = root.findViewById(R.id.textDirectory);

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

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        FileViewModel mViewModel = ViewModelProviders.of(this).get(FileViewModel.class);

        try
        {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        }

        catch (IOException | PGPException e)
        {
            e.printStackTrace();
        }

        fillSpinner(keySelect);

        /*
         * Button to encrypt files
         */
        encButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                String userID = giveIDSpinner(keySelect);
                lib = new PGPLib();

                String[] pathData = selectedFilePath.split("/");
                String fileNameEx = pathData[pathData.length - 1];

                System.out.println(selectedFilePath + " | " + userID + " | " + fileNameEx);

                try
                {
                    lib.encryptFile(selectedFilePath, keyStore, userID, selectedFilePath + ".pgp", false, false);
                    Toast.makeText(getActivity(), "Encryption successful", Toast.LENGTH_SHORT).show();
                }

                catch (PGPException | IOException e)
                {
                    Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                    e.printStackTrace();
                }
            }
        });

        /*
         * Button to decrypt files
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

        /*
         * Opens File-Explorer
         */
        expButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                performFileSearch();
            }
        });
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        selectedFile = data.getData();
        selectedFilePath = FileChooser.getPath(getContext(), selectedFile);


        if (requestCode == READ_REQUEST_CODE)
        {

            try
            {
                fileStream = getContext().getContentResolver().openInputStream(selectedFile);
                keyStream = new FileInputStream(FileChooser.getPath(getContext(), selectedFile));
                mDirectoryTextView.setText(selectedFilePath);
                encButton.setEnabled(true);
                checkKeyStatus();
            }

            catch (FileNotFoundException e)
            {
                Toast.makeText(getActivity(), "File not found", Toast.LENGTH_LONG).show();
                e.printStackTrace();
            }
        }
    }

    /**
     * Opens file explorer and user can select file to encrypt/decrypt
     */
    public void performFileSearch() {
        Intent fileintent = new Intent(Intent.ACTION_GET_CONTENT);
        fileintent.setType("*/*");

        try
        {
            startActivityForResult(fileintent, READ_REQUEST_CODE);
        }

        catch (ActivityNotFoundException e)
        {
            Log.e("tag", "No activity can handle picking a file. Showing alternatives.");
        }
    }

    /**
     * Checks conditions for button visibility
     */
    public void checkKeyStatus(){

        KeyPairInformation selectedTemp = keyStore.getKey(giveIDSpinner(keySelect));

        if(selectedTemp.hasPrivateKey() && !mDirectoryTextView.getText().equals("File Path"))
        {
            decButton.setEnabled(true);
            System.out.println("WE ARE HERE");
        }

        else{
            decButton.setEnabled(false);
        }

        if(mDirectoryTextView.equals("File Path"))
        {
            encButton.setEnabled(false);
            decButton.setEnabled(false);
        }
    }

    /**
     * Gives back the Email of a Key
     * @param selectSpinner Spinner with Keys
     * @return Email of selected Key
     */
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
                        Log.d("onclick", "Password value is: " + editTextInput);
                        pw = editTextInput;

                        String userID = giveIDSpinner(keySelect);
                        lib = new PGPLib();
                        String tempName = "/temp_private_key.asc";

                        try
                        {
                            keyStore.getKey(userID).exportPrivateKey(getActivity().getCacheDir() + tempName, true);
                        }

                        catch (NoPrivateKeyFoundException e)
                        {
                            e.printStackTrace();
                        }

                        catch (IOException e)
                        {
                            Toast.makeText(getActivity(), "Export of Private Key failed", Toast.LENGTH_LONG).show();

                            e.printStackTrace();
                        }

                        String tempPrivKey = getActivity().getCacheDir() + tempName;

                        try
                        {

                            if((keyStore.getKey(userID).checkPassword(pw)))
                            {

                                try
                                {
                                    System.out.println(selectedFilePath + " | " +  tempPrivKey + " | " + pw);
                                    lib.decryptFile(selectedFilePath, tempPrivKey, pw, selectedFilePath.substring(0, selectedFilePath.length() - 4));
                                    Toast.makeText(getActivity(), "Decryption successful", Toast.LENGTH_SHORT).show();

                                }

                                catch (PGPException e)
                                {
                                    Toast.makeText(getActivity(), "Decryption failed", Toast.LENGTH_LONG).show();
                                    e.printStackTrace();
                                }

                                catch (IOException e)
                                {
                                    Toast.makeText(getActivity(), "Decryption failed", Toast.LENGTH_LONG).show();
                                    e.printStackTrace();
                                }
                            }

                            else {
                                Toast.makeText(getActivity(), "Wrong Password", Toast.LENGTH_LONG).show();
                            }
                        }

                        catch (NoPrivateKeyFoundException e)
                        {
                            Toast.makeText(getActivity(), "No Private Key Found", Toast.LENGTH_LONG).show();
                            e.printStackTrace();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();
    }

    /**
     * Fills Spinner with Data
     */
    private void fillSpinner(Spinner spinner) {

        //Überprüft ob KeyFile leer ist
        if (keyStore.getUserIds() != null)
        {
            String[] keyData = keyStore.getUserIds();

            Vector<String> keys = new Vector<>(Arrays.asList(keyData).subList(0, keyStore.getUserIds().length));

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            spinner.setAdapter(adapterKeySelect);
            checkKeyStatus();
        }
    }
}