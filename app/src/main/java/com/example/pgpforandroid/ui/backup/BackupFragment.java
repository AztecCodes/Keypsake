package com.example.pgpforandroid.ui.backup;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.os.Bundle;
import android.util.Log;
import android.view.Display;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;

import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.didisoft.pgp.PGPLib;
import com.example.pgpforandroid.R;
import com.google.zxing.WriterException;

import java.io.IOException;
import java.util.Vector;

import androidmads.library.qrgenearator.QRGContents;
import androidmads.library.qrgenearator.QRGEncoder;

import static android.content.ContentValues.TAG;
import static androidx.core.content.ContextCompat.getSystemService;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Erstellung von Backups
 */
public class BackupFragment extends Fragment {

    private static final Context WINDOW_SERVICE = null;
    private BackupViewModel backupViewModel;
    private TextView textView;

    private Spinner backupSpinner;
    private Vector<String> keys;
    private KeyStore keyStore;

    private PGPLib lib;
    private PGPLib libDec;

    private Button qrButton;
    private Button decButton;

    private String encString;
    private String decString;
    private String part2;

    private View root;
    private String[] keyData;
    private EditText toEncrypt;
    private EditText passwordField;
    private Bitmap bitmap;
    private ImageView qrImage;
    private String qrKey = "hey";
    private QRGEncoder qrgEncoder;
    private String givenKey;



    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        backupViewModel =
                ViewModelProviders.of(this).get(BackupViewModel.class);
        View root = inflater.inflate(R.layout.fragment_backup, container, false);
        textView = root.findViewById(R.id.backupTitle);
        qrImage = root.findViewById(R.id.keyQRCode);
        qrButton = root.findViewById(R.id.buttonBackupShare);

        qrImage.setVisibility(View.GONE);



        try {
            keyStore = new KeyStore(getActivity().getCacheDir() +"pgp.keystore", "123");
        } catch (IOException e) {
            e.printStackTrace();
        } catch (PGPException e) {
            e.printStackTrace();
        }

        backupSpinner = root.findViewById(R.id.backupSpinner);
        fillSpinner();


        // Button zur Verschlüsselung von Dateien
        qrButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                givenKey = keyStore.getKey(backupSpinner.getSelectedItem().toString()).getRawPublicKeyRing().toString();
                generateQR(givenKey);

            }
        });

        return root;
    }

    //Füllt den Spinner mit Schlüsselwerten
    private void fillSpinner() {

        keys = new Vector<String>();

        //Überprüft ob KeyFile leer ist
        if(keyStore.getUserIds() != null) {
            keyData = keyStore.getUserIds();

            for (int i = 0; i < keyStore.getUserIds().length; i++) {
                keys.add(keyData[i]);

            }

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<String>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            backupSpinner.setAdapter(adapterKeySelect);
        }
    }

    private void generateQR(String value) {
        String publicKey;
        qrImage.setVisibility(View.VISIBLE);

        qrgEncoder = new QRGEncoder(value, null, QRGContents.Type.TEXT, 500);

        try {
            // Getting QR-Code as Bitmap
            bitmap = qrgEncoder.encodeAsBitmap();
            // Setting Bitmap to ImageView
            qrImage.setImageBitmap(bitmap);
        } catch (WriterException e) {
            Log.v(TAG, e.toString());
        }
    }
}