package com.aztec.pgpforandroid.ui.keys;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.Context;
import android.os.Bundle;
import android.util.Log;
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

import android.content.ClipboardManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.didisoft.pgp.KeyPairInformation;
import com.didisoft.pgp.KeyStore;
import com.didisoft.pgp.PGPException;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.ui.create.CreateFragment;
import com.aztec.pgpforandroid.ui.list.CustomListAdapter;
import com.aztec.pgpforandroid.ui.list.ListItem;
import com.didisoft.pgp.exceptions.NoPublicKeyFoundException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Vector;

import static androidx.core.content.ContextCompat.getSystemService;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment to manage key pairs
 */

public class KeyFragment extends Fragment {

    /**
     * View Listener
     * @param inflater Inflater
     * @param container Container
     * @param savedInstanceState Instance
     * @return View
     */

    MenuItem copyClip;
    View root;
    ListView lv;
    ListItem selectedItem;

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
         * Opens form to create new key pair
         */
        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);
            }
        });

        /*
         * Opens fragment to import keys
         */
        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionImportFragment);
            }
        });


        ArrayList userList = null;

        try
        {
            userList = getListData();
        }

        catch (IOException | PGPException e)
        {
            e.printStackTrace();
        }

        @SuppressLint("CutPasteId") final ListView lv = root.findViewById(R.id.listView);
        this.lv = lv;
        lv.setAdapter(new CustomListAdapter(getContext(), userList));
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> a, View v, int position, long id) {
                ListItem user = (ListItem) lv.getItemAtPosition(position);
                selectedItem = user;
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
                /*
                 * Copy Public Key To Clipboard
                 */
                Log.d("ToolBar Copy", String.valueOf(selectedItem.getLocation()));
                KeyStore keyHere = null;
                try {
                    keyHere = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");
                    OutputStream stream = new ByteArrayOutputStream();
                    KeyPairInformation keyPair = keyHere.getKey(selectedItem.getName());
                    try {
                        keyHere.exportPublicKey(stream, keyPair.getUserID(), true);
                        ClipboardManager clipboard = (ClipboardManager) getActivity().getSystemService(Context.CLIPBOARD_SERVICE);
                        ClipData clip = ClipData.newPlainText("PGP Public Key", stream.toString());
                        clipboard.setPrimaryClip(clip);

                        Toast.makeText(getActivity(), "Copied: " + " " + selectedItem.getName() + ", " + selectedItem.getLocation(), Toast.LENGTH_SHORT).show();

                        return true;
                    } catch (NoPublicKeyFoundException e) {
                        e.printStackTrace();
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                } catch (PGPException e) {
                    e.printStackTrace();
                }
                Toast.makeText(getActivity(), "Error: " + " " + "Could not copy public key", Toast.LENGTH_SHORT).show();
                return true;

            case R.id.toolbar_settings:
                NavController navController = Navigation.findNavController(getView());
                navController.navigate(R.id.actionSettingsFragment);
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Reads Key Data
     * @return Key Pair
     * @throws IOException Input/Output-Exception
     * @throws PGPException PGP-Exception
     */
    private ArrayList getListData() throws IOException, PGPException {
        ArrayList<ListItem> results = new ArrayList<>();

        KeyStore keyHere = new KeyStore(getActivity().getCacheDir() + "pgp.keystore", "123");

        if (keyHere.getUserIds() != null)
        {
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
     * Splits Email and UserID
     * @param name The UserID
     * @param oneortwo boolean email or name
     * @return Name or email address
     */
    private String splitName(String name, boolean oneortwo) {
        String[] parts = name.split("<");
        String userId = parts[0]; // Name
        String emailId = "<" + parts[1]; // Email

        if (oneortwo)
        {
            return userId;
        }

        else {
            return emailId;
        }
    }
}