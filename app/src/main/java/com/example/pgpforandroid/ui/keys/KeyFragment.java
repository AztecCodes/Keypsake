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

import com.example.pgpforandroid.MainActivity;
import com.example.pgpforandroid.R;
import com.example.pgpforandroid.ui.create.CreateFragment;
import com.example.pgpforandroid.ui.list.CustomListAdapter;
import com.example.pgpforandroid.ui.list.ListItem;

import java.util.ArrayList;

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
    private ListView simpleList;
    private String countryList[] = {"India", "China", "australia", "Portugle", "America", "NewZealand"};

    public View onCreateView(@NonNull LayoutInflater inflater,
                             final ViewGroup container, Bundle savedInstanceState) {
        keyViewModel =
                ViewModelProviders.of(this).get(KeyViewModel.class);
        View root = inflater.inflate(R.layout.fragment_keys, container, false);


        btnCreate = root.findViewById(R.id.newKey);
        btnImport = root.findViewById(R.id.importKey);


        simpleList = (ListView) root.findViewById(R.id.listView);

        /*
        ArrayAdapter<String> allItemsAdapter = new ArrayAdapter<String>(getActivity().getBaseContext(), android.R.layout.simple_list_item_1, countryList);
        simpleList.setAdapter(allItemsAdapter); */

        keyViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {

            }
        });

        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionCreateFragment);


            }
        });

        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {


                NavController navController = Navigation.findNavController(container);
                navController.navigate(R.id.actionImportFragment);


            }
        });

        ArrayList userList = getListData();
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

    private ArrayList getListData() {
        ArrayList<ListItem> results = new ArrayList<>();
        ListItem user1 = new ListItem();
        user1.setName("Suresh Dasari");
        user1.setDesignation("Team Leader");
        user1.setLocation("Hyderabad");
        results.add(user1);
        ListItem user2 = new ListItem();
        user2.setName("Rohini Alavala");
        user2.setDesignation("Agricultural Officer");
        user2.setLocation("Guntur");
        results.add(user2);
        ListItem user3 = new ListItem();
        user3.setName("Trishika Dasari");
        user3.setDesignation("Charted Accountant");
        user3.setLocation("Guntur");
        results.add(user3);
        return results;
    }

}