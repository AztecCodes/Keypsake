package com.example.pgpforandroid.ui.keys;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.didisoft.pgp.KeyPairInformation;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.example.pgpforandroid.MainActivity;
import com.example.pgpforandroid.R;
import com.example.pgpforandroid.ui.create.CreateFragment;
import com.example.pgpforandroid.ui.list.CustomListAdapter;
import com.example.pgpforandroid.ui.list.ListItem;

import java.io.IOException;
import java.lang.reflect.Array;
import java.security.Key;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Übersicht aller Schlüssel
 */


public class KeyFragment extends Fragment {

    private KeyViewModel keyViewModel;
    private ListView listView;
    private Button btnCreate;
    private Button btnImport;
    private KeyFragment keyFrag;
    private CreateFragment createFrag;
    private ListView simpleList;
    private KeyStore keyHere;
    private String[] userIdText;
    private KeyPairInformation[] keyPairs;


    public View onCreateView(@NonNull LayoutInflater inflater,
                             final ViewGroup container, Bundle savedInstanceState) {
        keyViewModel =
                ViewModelProviders.of(this).get(KeyViewModel.class);
        View root = inflater.inflate(R.layout.fragment_keys, container, false);


        btnCreate = root.findViewById(R.id.newKey);
        btnImport = root.findViewById(R.id.importKey);

        createFrag = new CreateFragment();

        simpleList = (ListView) root.findViewById(R.id.listView);

        keyViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {

            }
        });

        //Button öffnet Formular zur Erstellung eines neuen Schlüssels
        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);


            }
        });

        //Button öffnet Seite zur Importierung von Schlüsseln
        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionImportFragment);


            }
        });

        ArrayList userList = null;
        try {
            userList = getListData();
        } catch (IOException e) {
            e.printStackTrace();
        } catch (PGPException e) {
            e.printStackTrace();
        }
        final ListView lv = (ListView) root.findViewById(R.id.listView);
        lv.setAdapter(new CustomListAdapter(getContext(), userList));
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> a, View v, int position, long id) {
                ListItem user = (ListItem) lv.getItemAtPosition(position);
                Toast.makeText(getActivity(), "Selected :" + " " + user.getName()+", "+ user.getLocation(), Toast.LENGTH_SHORT).show();

            }
        });


        return root;
    }

    //Liest die Schlüsseldaten aus und stellt diese dar
    private ArrayList getListData() throws IOException, PGPException {
        ArrayList<ListItem> results = new ArrayList<>();

        keyHere = new KeyStore(getActivity().getCacheDir() +"pgp.keystore", "123");

        if (keyHere.getUserIds() != null) {
             keyPairs = keyHere.getKeys();

            Vector<ListItem> v = new Vector<ListItem>();

            for (int i = 0; i < keyHere.getUserIds().length; i++) {

                v.add(new ListItem());

                v.get(i).setName(splitName(keyPairs[i].getUserID(), true));
                v.get(i).setDesignation(splitName(keyPairs[i].getUserID(), false));
                v.get(i).setLocation(((Integer)keyPairs[i].getKeySize()).toString() + "-Bit");
                results.add(v.get(i));
            }

        }


        return results;
    }

    //Teil die UserID in Name und Email auf
    private String splitName(String name, boolean oneortwo) {
        String string = name;
        String[] parts = string.split("<");
        String userId = parts[0]; // Name
        String emailId = "<" + parts[1]; // Email

        if (oneortwo == true) {
            return userId;
        }

        else {
            return emailId;
        }

    }

}