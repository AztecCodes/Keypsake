package com.example.pgpforandroid.ui.create;

import androidx.lifecycle.ViewModelProviders;

import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import com.didisoft.pgp.CompressionAlgorithm;
import com.didisoft.pgp.CypherAlgorithm;
import com.didisoft.pgp.HashAlgorithm;
import com.didisoft.pgp.KeyAlgorithm;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPKeyPair;
import com.didisoft.pgp.exceptions.NoPublicKeyFoundException;
import com.example.pgpforandroid.R;
import com.example.pgpforandroid.ui.encrypt.EncryptViewModel;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.security.Key;

import static java.lang.Integer.parseInt;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Generierung von Schlüsselbunden
 */
public class CreateFragment extends Fragment {

    private CreateViewModel mViewModel;
    private Button generateButton;
    private EncryptViewModel encryptViewModel;
    private View root;
    private Spinner keySize;
    private Spinner keyExp;
    private EditText nameEdit;
    private EditText emailEdit;
    private EditText passwordEdit;
    private String convertKeysize;


    private int userKeySize;
    private long userKeyExpiration;
    private String userUserId;
    private String userPassword;
    private String[] arrayKeysize;
    private String[] arrayExp;
    private HashAlgorithm[] hashingAlgorithms;
    private CypherAlgorithm[] cyphers;
    private CompressionAlgorithm[] compressions;


    private PGPKeyPair key;
    private KeyStore keyStore;




    public static CreateFragment newInstance() {
        return new CreateFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable final ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root =  inflater.inflate(R.layout.fragment_create, container, false);



        String[] arraySpinner = new String[] {
                "1", "2", "3", "4", "5", "6", "7"
        };


        arrayKeysize = new String[] {
                "1024-Bit", "2048-Bit", "4096-Bit"
        };

        arrayExp = new String[] {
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

        keySize = (Spinner) root.findViewById(R.id.spinnerKeysize);
        keyExp = (Spinner) root.findViewById(R.id.generateKeysizefield);

        nameEdit = root.findViewById(R.id.generateNamefield);
        emailEdit = root.findViewById(R.id.generateEmailfield);
        passwordEdit = root.findViewById(R.id.generatePasswordfield);


        generateButton = (Button) root.findViewById(R.id.submitButton);

        ArrayAdapter<String> adapterKeysize = new ArrayAdapter<String>(getContext(),
                android.R.layout.simple_spinner_item, arrayKeysize);

        ArrayAdapter<String> adapterExp = new ArrayAdapter<String>(getContext(),
                android.R.layout.simple_spinner_item, arrayExp);

        keySize.setAdapter(adapterKeysize);
        keyExp.setAdapter(adapterExp);

        return root;

    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(CreateViewModel.class);
        // TODO: Use the ViewModel

        //Validiert die Eingabe der Daten im Formular wenn der Submit-Knopf gedrückt wird
        generateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                validateForm();

                try {
                    key = PGPKeyPair.generateKeyPair(userKeySize, userUserId, KeyAlgorithm.RSA, userPassword,
                                    compressions, hashingAlgorithms, cyphers, userKeyExpiration);
                    System.out.println(key.getUserID());

                    //TODO FIX THIS!
                        exportKeypair();
                        System.out.println("FAIL");


                } catch (PGPException | IOException e) {
                    System.out.println("Couldn't generate key :(");
                    e.printStackTrace();
                }
                // System.out.println(userKeySize);

            }
        });


    }

    public void validateForm() {
        userUserId = (nameEdit.getText().toString() + " " + "<" + emailEdit.getText().toString() + ">");
        userPassword = passwordEdit.getText().toString();
        userKeySize = bitConverter( keySize.getSelectedItem().toString());
        userKeyExpiration = getExpiration(keyExp.getSelectedItem().toString());


    }

    //Stellt die Angabe der Schlüsselstärke in Zahlen dar
    public int bitConverter(String bit){
      return parseInt(bit.substring(0, bit.length() - 4));
    }

    //Rechnet die Angabe der Gültigkeit des Schlüssels in Tage um
    public long getExpiration(String exp) {

        if(exp.equals("90 Days"))
        return 90;

        else if(exp.equals("180 Days"))
            return 180;

        else if(exp.equals("1 Year"))
            return 365;

        else if(exp.equals("2 Years"))
            return 730;

        else if(exp.equals("5 Years"))
            return 1825;
        else
            return 0;
    }

    //TODO FIX THIS METHOD
    public void exportKeypair() throws IOException, PGPException {
        keyStore = new KeyStore("mytest.keystore", "123");
        // initialize the key store
        key.exportKeyRing("hey.asc");
        keyStore.importKeyRing("hey.asc");

      System.out.println(keyStore.listKeys()) ;
        // key.exportKeyRing("test" + ".asc");
        // export the key pair








    }


}