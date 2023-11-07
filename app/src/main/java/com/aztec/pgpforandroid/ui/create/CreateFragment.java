package com.aztec.pgpforandroid.ui.create;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.didisoft.pgp.CompressionAlgorithm;
import com.didisoft.pgp.CypherAlgorithm;
import com.didisoft.pgp.HashAlgorithm;
import com.didisoft.pgp.KeyAlgorithm;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.aztec.pgpforandroid.R;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.lang.Integer.parseInt;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Class to create key pairs
 */

public class CreateFragment extends Fragment {

    //Variablen
    public static KeyStore keyStore;
    private Button generateButton;
    private Spinner keySize;
    private Spinner keyExp;

    private EditText keyExpDate;
    private EditText nameEdit;
    private EditText emailEdit;
    private EditText passwordEdit;
    private int userKeySize;
    private long userKeyExpiration;
    private String userUserId;
    private String userPassword;
    private HashAlgorithm[] hashingAlgorithms;
    private CypherAlgorithm[] cyphers;
    private CompressionAlgorithm[] compressions;
    private MenuItem copyClip;
    private CreateViewModel mViewModel;
    private View root;



    /**
     * Erstellt View
     *
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState View
     * @return The View
     */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable final ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_create, container, false);

        setHasOptionsMenu(true);

        return root;
    }

    /**
     * Activity-Listener
     *
     * @param savedInstanceState The Instance
     */
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(CreateViewModel.class);

        try
        {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        }

        catch (IOException | PGPException e)
        {
            e.printStackTrace();
        }

        // preferred hashing algorithms
        hashingAlgorithms = new HashAlgorithm[]
                {HashAlgorithm.SHA1,
                        HashAlgorithm.SHA256,
                        HashAlgorithm.SHA384,
                        HashAlgorithm.SHA512,
                        HashAlgorithm.MD5};

        // preferred symmetric key algorithms
        cyphers = new CypherAlgorithm[]
                {CypherAlgorithm.CAST5,
                        CypherAlgorithm.AES_128,
                        CypherAlgorithm.AES_192,
                        CypherAlgorithm.AES_256,
                        CypherAlgorithm.TWOFISH};

        // preferred compression algorithms
        compressions = new CompressionAlgorithm[]
                {CompressionAlgorithm.ZIP,
                        CompressionAlgorithm.ZLIB,
                        CompressionAlgorithm.UNCOMPRESSED};

        keySize = root.findViewById(R.id.spinnerKeysize);
        keyExp = root.findViewById(R.id.generateKeysizefield);
        keyExpDate = root.findViewById(R.id.keyExpDate);

        nameEdit = root.findViewById(R.id.generateNamefield);
        emailEdit = root.findViewById(R.id.generateEmailfield);
        passwordEdit = root.findViewById(R.id.generatePasswordfield);

        generateButton = root.findViewById(R.id.submitButton);


        ArrayAdapter<String> adapterKeysize = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_item, mViewModel.getKeySizes());

        ArrayAdapter<String> adapterExp = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_item, mViewModel.getExpirations());

        keySize.setAdapter(adapterKeysize);
        keySize.setSelection(1);
        keyExp.setAdapter(adapterExp);
        keyExp.setSelection(5);

        //Validates the form entries of the user when button is pressed
        generateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                validateForm();

                if (isEmpty(nameEdit.getText().toString(), nameEdit) || isEmpty(emailEdit.getText().toString(), emailEdit) || isEmpty(passwordEdit.getText().toString(), passwordEdit) || !mViewModel.isEmailValid(emailEdit.getText().toString()))
                {

                    if (isEmpty(nameEdit.getText().toString(), nameEdit))
                    {
                        nameEdit.setError("First name is required!");
                    }

                    if (isEmpty(emailEdit.getText().toString(), emailEdit))
                    {
                        emailEdit.setError("Email is required!");
                    }

                    if (!mViewModel.isEmailValid(emailEdit.getText().toString()) && !isEmpty(emailEdit.getText().toString(), emailEdit))
                    {
                        emailEdit.setError("Please in Email format!");
                    }

                    if (isEmpty(passwordEdit.getText().toString(), passwordEdit))
                    {
                        passwordEdit.setError("Password is required!");
                    }
                }

                else {
                    doKeyGen(userUserId, userPassword, userKeySize, userKeyExpiration);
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
                navController.navigate(R.id.actionSettingsCreate);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Generates the Key Pair
     */
    public void doKeyGen(String keyID, String keyPassword, int keySize, long keyExpiration) {

        try
        {
            keyStore.generateKeyPair(keySize, keyID, KeyAlgorithm.RSA, keyPassword,
                    compressions, hashingAlgorithms, cyphers, keyExpiration);

            NavController navController = Navigation.findNavController(getView());
            navController.navigate(R.id.actionFragmentKeys);
        }

        catch (PGPException e)
        {
        //    System.out.println("Key generation failed");
            e.printStackTrace();
        }
    }

    /**
     * Validates User Data
     */
    public void validateForm() {
        userUserId = (nameEdit.getText().toString() + " " + "<" + emailEdit.getText().toString() + ">");
        userPassword = passwordEdit.getText().toString();
        userKeySize = mViewModel.bitConverter(keySize.getSelectedItem().toString());
        userKeyExpiration = mViewModel.getExpiration(keyExp.getSelectedItem().toString());

       // System.out.println(userKeyExpiration);
    }

    /**
     * Checks if the field is empty
     *
     * @param string Text
     * @param field Entry
     * @return true/false value
     */
    public boolean isEmpty(String string, EditText field) {

        return TextUtils.isEmpty(field.getText());
    }
}