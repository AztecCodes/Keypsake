package com.example.pgpforandroid.ui.create;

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
import com.example.pgpforandroid.R;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.lang.Integer.parseInt;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Methode zur Erstellung von Schlüsselpaaren
 */

public class CreateFragment extends Fragment {

    //Variablen
    public static KeyStore keyStore;
    private Button generateButton;
    private Spinner keySize;
    private Spinner keyExp;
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


    /**
     * Erstellt View
     *
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState View
     * @return Die View
     */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable final ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_create, container, false);

        setHasOptionsMenu(true);



        try {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        } catch (IOException | PGPException e) {
            e.printStackTrace();
        }

        //Auswahl der Schlüsselstärke
        String[] arrayKeysize = new String[]{
                "1024-Bit", "2048-Bit", "4096-Bit"
        };

        //Auswahl der Ablaufzeit
        String[] arrayExp = new String[]{
                "90 Days", "180 Days", "1 Year", "2 Years", "5 Years", "Never"
        };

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

        nameEdit = root.findViewById(R.id.generateNamefield);
        emailEdit = root.findViewById(R.id.generateEmailfield);
        passwordEdit = root.findViewById(R.id.generatePasswordfield);

        generateButton = root.findViewById(R.id.submitButton);

        ArrayAdapter<String> adapterKeysize = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_item, arrayKeysize);

        ArrayAdapter<String> adapterExp = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_item, arrayExp);

        keySize.setAdapter(adapterKeysize);
        keySize.setSelection(1);
        keyExp.setAdapter(adapterExp);
        keyExp.setSelection(5);

        return root;

    }


    /**
     * Activity-Listener
     *
     * @param savedInstanceState Die Instanz
     */
    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        CreateViewModel mViewModel = ViewModelProviders.of(this).get(CreateViewModel.class);

        //Validiert die Eingabe der Daten im Formular wenn der Submit-Knopf gedrückt wird, Schlüssel wird generiert
        generateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                validateForm();

                if (isEmpty(nameEdit.getText().toString(), nameEdit) || isEmpty(emailEdit.getText().toString(), emailEdit) || isEmpty(passwordEdit.getText().toString(), passwordEdit) || !isEmailValid(emailEdit.getText().toString())) {

                    if (isEmpty(nameEdit.getText().toString(), nameEdit)) {
                        nameEdit.setError("First name is required!");

                    }

                    if (isEmpty(emailEdit.getText().toString(), emailEdit)) {
                        emailEdit.setError("Email is required!");

                    }

                    if (!isEmailValid(emailEdit.getText().toString()) && !isEmpty(emailEdit.getText().toString(), emailEdit)) {
                        emailEdit.setError("Please in Email format!");

                    }

                    if (isEmpty(passwordEdit.getText().toString(), passwordEdit)) {
                        passwordEdit.setError("Password is required!");

                    }
                } else {
                    doKeyGen();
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
     * Generiert Schlüsselpaar
     */
    public void doKeyGen() {

        try {

            keyStore.generateKeyPair(userKeySize, userUserId, KeyAlgorithm.RSA, userPassword,
                    compressions, hashingAlgorithms, cyphers, userKeyExpiration);

            NavController navController = Navigation.findNavController(getView());
            navController.navigate(R.id.actionFragmentKeys);

        }

        catch (PGPException e) {
        //    System.out.println("Key generation failed");
            e.printStackTrace();
        }

    }


    /**
     * Überprüft ob Email im richtigen Format ist
     *
     * @param email Die Email
     * @return boolean true for valid false for invalid
     */
    public boolean isEmailValid(String email) {
        String expression = "^[\\w\\.-]+@([\\w\\-]+\\.)+[A-Z]{2,4}$";
        Pattern pattern = Pattern.compile(expression, Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(email);
        return matcher.matches();
    }


    /**
     * Validiert die Eingaben im Formular
     */
    public void validateForm() {
        userUserId = (nameEdit.getText().toString() + " " + "<" + emailEdit.getText().toString() + ">");
        userPassword = passwordEdit.getText().toString();
        userKeySize = bitConverter(keySize.getSelectedItem().toString());
        userKeyExpiration = getExpiration(keyExp.getSelectedItem().toString());

       // System.out.println(userKeyExpiration);
    }

    /**
     * Konvertiert Bits
     *
     * @param bit Ein Bit
     * @return Ergebnis
     */
    public int bitConverter(String bit) {
        return parseInt(bit.substring(0, bit.length() - 4));
    }

    /**
     * Errechnet die Angabe der Gültigkeit des Schlüsselpaars
     *
     * @param exp Die Gültigkeit
     * @return exp Die Gültigkeit des Schlüsselpaars
     */
    public long getExpiration(String exp) {

        switch (exp) {
            case "90 Days":
                return 90;
            case "180 Days":
                return 180;
            case "1 Year":
                return 365;
            case "2 Years":
                return 730;
            case "5 Years":
                return 1825;
            default:
                return 0;
        }
    }

    /**
     * Überprüft ob Feld leer ist
     *
     * @param string Text
     * @param field Eingabefeld
     * @return true/false Wert
     */
    public boolean isEmpty(String string, EditText field) {

        return TextUtils.isEmpty(field.getText());
    }

}