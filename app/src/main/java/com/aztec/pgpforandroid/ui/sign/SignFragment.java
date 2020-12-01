package com.aztec.pgpforandroid.ui.sign;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.DialogInterface;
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

import com.didisoft.pgp.HashAlgorithm;
import com.didisoft.pgp.KeyPairInformation;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.aztec.pgpforandroid.R;

import java.io.IOException;
import java.util.Arrays;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment to Sign/Verify
 */
public class SignFragment extends Fragment {

    //Variablen
    private KeyStore keyStore;
    private Button signButton;
    private Button verifyButton;
    private Button textButton;
    private Button fileButton;
    private Button chooseFile;
    private Spinner keySelect;
    private EditText signText;
    private String pw;
    private EditText one;
    private MenuItem copyClip;


    /**
     * Returns instance
     * @return Instance
     */
    public static SignFragment newInstance() {
        return new SignFragment();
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
        View root = inflater.inflate(R.layout.fragment_sign, container, false);

        try
        {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        }

        catch (IOException | PGPException e)
        {
            e.printStackTrace();
        }

        signButton = root.findViewById(R.id.buttonSignSign);
        verifyButton = root.findViewById(R.id.buttonSignVerify);
        fileButton = root.findViewById(R.id.buttonSignFile);
        textButton = root.findViewById(R.id.buttonSignText);
        chooseFile = root.findViewById(R.id.signExplorer);
        signText = root.findViewById(R.id.signTextField);
        keySelect = root.findViewById(R.id.signSpinnerKey);

        signButton.setEnabled(false);
        verifyButton.setEnabled(false);
        signText.setEnabled(false);
        chooseFile.setEnabled(false);

        setHasOptionsMenu(true);

        fillSpinner();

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
                navController.navigate(R.id.actionSettingsSign);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * ActivityListener
     * @param savedInstanceState Instance
     */
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        //Variablen
        SignViewModel mViewModel = ViewModelProviders.of(this).get(SignViewModel.class);

        /*
         * Button unlocks text field
         */
        textButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                textButton.setEnabled(false);

                signButton.setEnabled(true);
                verifyButton.setEnabled(true);
                signText.setEnabled(true);
                fileButton.setEnabled(true);
                chooseFile.setEnabled(false);

                checkKeyStatus();
            }
        });

        /*
         * Button unlocks file explorer
         */
        fileButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fileButton.setEnabled(false);

                textButton.setEnabled(true);
                signButton.setEnabled(true);
                verifyButton.setEnabled(true);
                signText.setEnabled(true);
                chooseFile.setEnabled(true);

                checkKeyStatus();
            }
        });

        /*
         * Button to sign
         */
        signButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                if (signText.getText().toString().isEmpty())
                {
                    signText.setError("Text is empty!");

                }

                else {
                    showPassDialog();
                }
            }
        });

        /*
         * Button to verify
         */
        verifyButton.setOnClickListener(new View.OnClickListener() {
            @SuppressLint("SetTextI18n")
            @Override
            public void onClick(View v) {

                if (signText.getText().toString().isEmpty())
                {
                    signText.setError("Text is empty!");

                }

                else {

                    if (verifyMessage(keySelect.getSelectedItem().toString()))
                    {

                        signText.setText("Successfully verified!");
                    }

                    else {

                        signText.setText("Verification failed!");
                    }

                }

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

    /**
     * Checks if Key Pair has private key and disables/enables sign button
     */
    public void checkKeyStatus() {

        KeyPairInformation selectedTemp = keyStore.getKey(giveIDSpinner(keySelect));

        if(!fileButton.isEnabled() || !textButton.isEnabled())
        {
            if (selectedTemp.hasPrivateKey())
            {
                signButton.setEnabled(true);
            }

            else {
                signButton.setEnabled(false);
            }
        }
    }

    /**
     * Gets the Email of the Key
     * @param selectSpinner Spinner with Key Data
     * @return Email of selected key
     */
    public String giveIDSpinner(Spinner selectSpinner){
        String string = selectSpinner.getSelectedItem().toString();
        String[] parts = string.split("<");
        String part2 = parts[1]; // 034556
        part2 = part2.substring(0, part2.length() - 1);

        return part2;
    }


    /**
     * Fills spinner with data
     */
    private void fillSpinner() {

        //Überprüft ob KeyFile leer ist
        if (keyStore.getUserIds() != null)
        {
            String[] keyData = keyStore.getUserIds();

            Vector<String> keys = new Vector<>(Arrays.asList(keyData).subList(0, keyStore.getUserIds().length));

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            keySelect.setAdapter(adapterKeySelect);
        }
    }

    /**
     * Creates password dialogue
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

                        signText.setText(signMessage(keySelect.getSelectedItem().toString()));

                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();
    }

    /**
     * Method to sign messages
     * @param string The message to sign
     * @return The signed message
     */
    private String signMessage(String string) {
        String[] parts = string.split("<");
        String part4 = parts[1];
        part4 = part4.substring(0, part4.length() - 1);

        PGPLib lib = new PGPLib();

        try
        {

            keyStore.exportPrivateKey(getActivity().getCacheDir() + "/sign_privatepgp.asc", part4, false);
            String clearSigned = lib.clearSignString(signText.getText().toString(), getActivity().getCacheDir() + "/sign_privatepgp.asc", pw, HashAlgorithm.SHA1);
            Toast.makeText(getActivity(), "Signature successful", Toast.LENGTH_SHORT).show();
            return clearSigned;

        }

        catch (PGPException | IOException e)
        {
            Toast.makeText(getActivity(), "Signature failed", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            return "ERROR";
        }
    }



    /**
     * Method to verify messages
     * @param string Message to verify
     * @return true/false if verified
     */
    private boolean verifyMessage(String string) {

        String[] parts = string.split("<");
        String part5 = parts[1]; // 034556
        part5 = part5.substring(0, part5.length() - 1);
        PGPLib libOne = new PGPLib();

        try
        {
            StringBuffer decryptedMessage = new StringBuffer();
            keyStore.exportPublicKey(getActivity().getCacheDir() + "/verify_publicpgp.asc", part5, false);
            boolean validSignature = libOne.verifyString(signText.getText().toString(), getActivity().getCacheDir() + "/verify_publicpgp.asc", decryptedMessage);
            Toast.makeText(getActivity(), "Verification successful", Toast.LENGTH_SHORT).show();

            return validSignature;
        }

        catch (PGPException | IOException | NullPointerException e)
        {
            Toast.makeText(getActivity(), "Verification failed", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            return false;
        }
    }
}