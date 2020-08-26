package com.example.pgpforandroid.ui.keys;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.didisoft.pgp.KeyPairInformation;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.example.pgpforandroid.R;
import com.example.pgpforandroid.ui.create.CreateFragment;
import com.example.pgpforandroid.ui.list.CustomListAdapter;
import com.example.pgpforandroid.ui.list.ListItem;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Vector;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment zur Verwaltung von Schlüsseln
 */

public class KeyFragment extends Fragment {

    /**
     * View Listener
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState Instanz
     * @return View
     */

    MenuItem copyClip;
    View root;

    public View onCreateView(@NonNull LayoutInflater inflater,
                             final ViewGroup container, Bundle savedInstanceState) {
        KeyViewModel keyViewModel = ViewModelProviders.of(this).get(KeyViewModel.class);
        root = inflater.inflate(R.layout.fragment_keys, container, false);

        setHasOptionsMenu(true);

        Button btnCreate = root.findViewById(R.id.newKey);
        Button btnImport = root.findViewById(R.id.importKey);

        CreateFragment createFrag = new CreateFragment();


        keyViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {

            }
        });

        /*
         * Öffnet Formular zur Erstellung eines Schlüsselpaares
         */
        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);

            }
        });

        /*
         * Öffnet Fragment zur Importierung von Schlüsseln
         */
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
        } catch (IOException | PGPException e) {
            e.printStackTrace();
        }
        @SuppressLint("CutPasteId") final ListView lv = root.findViewById(R.id.listView);
        lv.setAdapter(new CustomListAdapter(getContext(), userList));
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> a, View v, int position, long id) {
                ListItem user = (ListItem) lv.getItemAtPosition(position);
                Toast.makeText(getActivity(), "Selected :" + " " + user.getName() + ", " + user.getLocation(), Toast.LENGTH_SHORT).show();
                copyClip.setVisible(true);

            }
        });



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
                navController.navigate(R.id.actionSettingsFragment);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Liest Schlüsseldaten aus und stellt diese dar
     * @return Schlüsselpaare
     * @throws IOException Input/Output-Fehler
     * @throws PGPException PGP-Fehler
     */
    private ArrayList getListData() throws IOException, PGPException {
        ArrayList<ListItem> results = new ArrayList<>();

        KeyStore keyHere = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");

        if (keyHere.getUserIds() != null) {
            KeyPairInformation[] keyPairs = keyHere.getKeys();

            Vector<ListItem> v = new Vector<>();

            for (int i = 0; i < keyHere.getUserIds().length; i++) {

                v.add(new ListItem());

                v.get(i).setName(splitName(keyPairs[i].getUserID(), true));
                v.get(i).setDesignation(splitName(keyPairs[i].getUserID(), false));
                v.get(i).setLocation(((Integer) keyPairs[i].getKeySize()).toString() + "-Bit");
                results.add(v.get(i));
            }

        }

        return results;
    }



    /**
     * Teilt User-ID in Name und Email auf
     * @param name Die UserID
     * @param oneortwo boolean Email oder Name
     * @return Name oder Email-Adresse
     */
    private String splitName(String name, boolean oneortwo) {
        String[] parts = name.split("<");
        String userId = parts[0]; // Name
        String emailId = "<" + parts[1]; // Email

        if (oneortwo) {
            return userId;
        } else {
            return emailId;
        }

    }





}