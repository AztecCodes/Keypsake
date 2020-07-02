package com.example.pgpforandroid.ui.create;

import androidx.lifecycle.ViewModelProviders;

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

import com.example.pgpforandroid.R;
import com.example.pgpforandroid.ui.encrypt.EncryptViewModel;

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
                "512-Bit", "1024-Bit", "2048-Bit", "4096-Bit"
        };

        arrayExp = new String[] {
                "90 Days", "180 Days", "1 Year", "2 Years", "5 Years", "Never"
        };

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

                userUserId = (nameEdit.getText().toString() + " " + "<" + emailEdit.getText().toString() + ">");
                userPassword = passwordEdit.getText().toString();

                keySize.getSelectedItem().toString();



            }
        });


    }

    public int bitConverter(String bit){

      return 0;
    }


}