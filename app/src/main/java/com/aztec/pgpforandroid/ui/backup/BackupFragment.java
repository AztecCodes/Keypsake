package com.aztec.pgpforandroid.ui.backup;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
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
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.aztec.pgpforandroid.R;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Vector;

import androidmads.library.qrgenearator.QRGContents;
import androidmads.library.qrgenearator.QRGEncoder;

import static android.content.ContentValues.TAG;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment zur Erstellung von Backups
 */
public class BackupFragment extends Fragment {

    //Variablen

    private static final int BACKUP_REQUEST_CODE = 50;

    private Spinner backupSpinner;
    private KeyStore keyStore;

    private OutputStream output;
    private Button qrButton;
    private Button exportButton;

    private EditText one;
    private ImageView qrImage;
    private String givenKey;
    private String pw;

    private MenuItem copyClip;

    /**
     * Erstellt View
     *
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState Instanz
     * @return Die View
     */
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        BackupViewModel backupViewModel = ViewModelProviders.of(this).get(BackupViewModel.class);
        View root = inflater.inflate(R.layout.fragment_backup, container, false);
        TextView textView = root.findViewById(R.id.backupTitle);

        qrImage = root.findViewById(R.id.keyQRCode);
        qrButton = root.findViewById(R.id.buttonBackupShare);
        exportButton = root.findViewById(R.id.buttonBackupExport);

        qrImage.setVisibility(View.GONE);
        setHasOptionsMenu(true);

        try
        {
            keyStore = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
        }

        catch (IOException | PGPException e) {
            e.printStackTrace();
        }

        backupSpinner = root.findViewById(R.id.backupSpinner);
        fillSpinner();

        backupSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {

            @Override
            public void onItemSelected(AdapterView<?> arg0, View arg1,
                                       int arg2, long arg3) {
                String msupplier = backupSpinner.getSelectedItem().toString();

                qrImage.setImageBitmap(null);

                if (keyStore.getKey(backupSpinner.getSelectedItem().toString()).getKeySize() == 1024 || keyStore.getKey(backupSpinner.getSelectedItem().toString()).getKeySize() == 2048)
                {
                    qrButton.setText("Show QR-Code");

                }

                else {
                    qrButton.setText("Copy");
                }
                Log.e("Selected item : ", msupplier);
            }

            @Override
            public void onNothingSelected(AdapterView<?> arg0) {

            }
        });

        // Button opens Camera to scan QR-Code
        qrButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                if (keyStore.getKey(backupSpinner.getSelectedItem().toString()).getKeySize() == 1024 || keyStore.getKey(backupSpinner.getSelectedItem().toString()).getKeySize() == 2048)
                {
                    qrButton.setText("Show QR-Code");

                }

                else {
                    qrButton.setText("Copy");
                }

                try
                {
                    keyStore.getKey(backupSpinner.getSelectedItem().toString()).exportPublicKey(output = new OutputStream() {
                        private final StringBuilder string = new StringBuilder();

                        @Override
                        public void write(int x) {
                            this.string.append((char) x);
                        }

                        public String toString() {
                            return this.string.toString();
                        }
                    }, true);
                }

                catch (IOException e)
                {
                    e.printStackTrace();
                }

                String outputString = output.toString();
                System.out.println(outputString);
                givenKey = outputString;

                if (keyStore.getKey(backupSpinner.getSelectedItem().toString()).getKeySize() == 1024 || keyStore.getKey(backupSpinner.getSelectedItem().toString()).getKeySize() == 2048)
                {
                    try
                    {
                        //TODO Fix Data Too Big for QR-Code
                        qrImage.setImageBitmap(textToImage(givenKey, 1000, 1000));
                    }

                    catch (WriterException e)
                    {
                        System.out.println("FAILED QR CODE");
                        e.printStackTrace();
                    }
                    generateQR(givenKey);
                }

                else {
                    Toast.makeText(getActivity(), "Copied to clipboard!", Toast.LENGTH_SHORT).show();
                }
            }
        });

        // Button exports public key to file
        exportButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

            chooseDirectory();

            }
        });

        return root;
    }


    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == BACKUP_REQUEST_CODE)
        {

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
                navController.navigate(R.id.actionSettingsBackup);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Füllt Spinner mit Schlüsselwerten
     */
    private void fillSpinner() {

        //Überprüft ob KeyFile leer ist
        if (keyStore.getUserIds() != null)
        {
            String[] keyData = keyStore.getUserIds();

            Vector<String> keys = new Vector<>(Arrays.asList(keyData).subList(0, keyStore.getUserIds().length));

            ArrayAdapter<String> adapterKeySelect = new ArrayAdapter<>(getContext(),
                    android.R.layout.simple_spinner_item, keys);

            backupSpinner.setAdapter(adapterKeySelect);
        }
    }

    public void chooseDirectory(){
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addCategory(Intent.CATEGORY_DEFAULT);
        startActivityForResult(Intent.createChooser(i, "Choose directory"), BACKUP_REQUEST_CODE);
    }

    /**
     * Generiert QR-Code
     *
     * @param value Text welcher als QR-Code ausgegeben werden soll
     */
    private void generateQR(String value) {
        qrImage.setVisibility(View.VISIBLE);

        QRGEncoder qrgEncoder = new QRGEncoder(value, null, QRGContents.Type.TEXT, 1000);

        try
        {
            // Getting QR-Code as Bitmap
            Bitmap bm = qrgEncoder.encodeAsBitmap();
            qrImage.setImageBitmap(bm);
        }

        catch (WriterException e)
        {
            Log.v(TAG, e.toString());
        }
    }

    /**
     * Erstellt Passwortdialog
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

                        //TODO Implement export function here
                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();
    }


    /**
     * Wandelt Text zu Bild um
     *
     * @param text   Text
     * @param width  Breite
     * @param height Höhe
     * @return Bild
     * @throws WriterException Wenn beim writing ein Problem entsteht
     * @throws NullPointerException Wenn ein Objekt null ist
     */
    private Bitmap textToImage(String text, int width, int height) throws WriterException, NullPointerException {
        BitMatrix bitMatrix;

        try
        {
            bitMatrix = new MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE,
                    width, height, null);
        }

        catch (IllegalArgumentException Illegalargumentexception)
        {
            return null;
        }

        int bitMatrixWidth = bitMatrix.getWidth();
        int bitMatrixHeight = bitMatrix.getHeight();
        int[] pixels = new int[bitMatrixWidth * bitMatrixHeight];

        int colorWhite = 0xFFFFFFFF;
        int colorBlack = 0xFF000000;

        for (int y = 0; y < bitMatrixHeight; y++) {
            int offset = y * bitMatrixWidth;
            for (int x = 0; x < bitMatrixWidth; x++) {
                pixels[offset + x] = bitMatrix.get(x, y) ? colorBlack : colorWhite;
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(bitMatrixWidth, bitMatrixHeight, Bitmap.Config.ARGB_4444);

        bitmap.setPixels(pixels, 0, width, 0, 0, bitMatrixWidth, bitMatrixHeight);
        return bitmap;
    }
}