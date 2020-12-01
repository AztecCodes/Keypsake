package com.aztec.pgpforandroid.ui.text;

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

import com.didisoft.pgp.KeyPairInformation;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.didisoft.pgp.exceptions.NoPrivateKeyFoundException;
import com.aztec.pgpforandroid.R;

import java.io.IOException;
import java.util.Arrays;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment to encrypt and decrypt messages
 */
public class TextFragment extends Fragment {

    //Variablen
    private Spinner keySelect;
    private KeyStore keyStore;

    private PGPLib lib;
    private PGPLib libDec;

    private String encString;
    private String decString;
    private String pw;

    private View root;

    private EditText toEncrypt;
    private EditText one;

    private MenuItem copyClip;

    private Button decButton;
    private Button encButton;

    /**
     * New Instance
     * @return Instance
     */
    public static TextFragment newInstance() {
        return new TextFragment();
    }

    /**
     * View-Listener
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState Instance
     * @return View
     */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        root = inflater.inflate(R.layout.fragment_text, container, false);

        setHasOptionsMenu(true);


        try {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        } catch (IOException | PGPException e) {
            e.printStackTrace();
        }

        return root;
    }

    /**
     * Activity-Listener
     * @param savedInstanceState Instance
     */
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        TextViewModel mViewModel = ViewModelProviders.of(this).get(TextViewModel.class);

        encButton = root.findViewById(R.id.buttonTextEncrypt);
        decButton = root.findViewById(R.id.buttonTextDecrypt);

        toEncrypt = root.findViewById(R.id.textTextfield);

        fillSpinner();


        /*
         * Button Listener to decrypt messages
         */
        encButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                lib = new PGPLib();

                if (toEncrypt.getText().toString().isEmpty())
                {

                    toEncrypt.setError("Text is empty!");

                }

                else {
                    try
                    {
                        encString = lib.encryptString(toEncrypt.getText().toString(), keyStore,giveIDSpinner(keySelect));

                        Toast.makeText(getActivity(), "Encryption successful", Toast.LENGTH_SHORT).show();
                        toEncrypt.setText(encString);

                    }

                    catch (PGPException e)
                    {
                        Toast.makeText(getActivity(), "Encryption failed", Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                    }

                    catch (IOException e)
                    {
                        Toast.makeText(getActivity(), "Decryption failed", Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                    }
                }
            }
        });

        /*
         * Button Listener to encrypt messages
         */
        decButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                if (toEncrypt.getText().toString().isEmpty())
                {
                    toEncrypt.setError("Text is empty!");
                }

                else {
                       showPassDialog();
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

    public String giveIDSpinner(Spinner selectSpinner){
        String string = selectSpinner.getSelectedItem().toString();
        String[] parts = string.split("<");
        String part2 = parts[1]; // 034556
        part2 = part2.substring(0, part2.length() - 1);

        return part2;
    }


    public void checkKeyStatus() {

        KeyPairInformation selectedTemp = keyStore.getKey(giveIDSpinner(keySelect));

        if(selectedTemp.hasPrivateKey())
        {
            decButton.setEnabled(true);
        }

        else {
            decButton.setEnabled(false);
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
                navController.navigate(R.id.actionSettingsText);
                return true;

            default:
                return super.onOptionsItemSelected(item);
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

                        String stringy = keySelect.getSelectedItem().toString();
                        String[] partsY = stringy.split("<");
                        String part3 = partsY[1];
                        part3 = part3.substring(0, part3.length() - 1);
                        libDec = new PGPLib();

                        try
                        {
                            if (keyStore.getKey(part3).checkPassword(pw))
                            {
                                try
                                {
                                    keyStore.exportPrivateKey(getActivity().getCacheDir() + "/decrypt_privatepgp.asc", part3, false);
                                    decString = libDec.decryptString(toEncrypt.getText().toString(), getActivity().getCacheDir() + "/decrypt_privatepgp.asc", pw, "UTF-8");
                                    Toast.makeText(getActivity(), "Decryption successful", Toast.LENGTH_SHORT).show();
                                    toEncrypt.setText(decString);


                                }

                                catch (PGPException | IOException e)
                                {
                                    Toast.makeText(getActivity(), "Decryption failed", Toast.LENGTH_SHORT).show();
                                    e.printStackTrace();
                                }

                            }

                            else {
                                Toast.makeText(getActivity(), "Wrong Password", Toast.LENGTH_SHORT).show();

                            }
                        }

                        catch (NoPrivateKeyFoundException e)
                        {
                            e.printStackTrace();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();
    }

    /**
     * Fills spinner with data
     */
    private void fillSpinner() {

        keySelect = root.findViewById(R.id.textKeySpinner);

        //Überprüft ob KeyFile leer ist
        if (keyStore.getUserIds() != null)
        {
            String[] keyData = keyStore.getUserIds();

            Vector<String> keys = new Vector<>(Arrays.asList(keyData).subList(0, keyStore.getUserIds().length));

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            keySelect.setAdapter(adapterKeySelect);

            checkKeyStatus();
        }
    }
}