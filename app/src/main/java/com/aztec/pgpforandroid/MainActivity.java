package com.aztec.pgpforandroid;

import android.Manifest;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.FragmentTransaction;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.aztec.pgpforandroid.ui.backup.BackupFragment;
import com.aztec.pgpforandroid.ui.encrypt.EncryptFragment;
import com.aztec.pgpforandroid.ui.keys.KeyFragment;
import com.google.android.material.navigation.NavigationView;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * MainActivity
 */
public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    //Variablen
    private static final int READ_STORAGE_PERMISSION_REQUEST_CODE = 1;
    private static final int WRITE_STORAGE_PERMISSION_REQUEST_CODE = 15;
    private AppBarConfiguration mAppBarConfiguration;
    private KeyFragment thisFrag;
    private Toolbar toolbar;
    private FragmentTransaction ft;

    /**
     * View-Listener
     * @param savedInstanceState Instanz
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        DrawerLayout drawer = findViewById(R.id.drawer_layout);

        NavigationView navigationView = findViewById(R.id.nav_view);

        // Passing each menu ID as a set of Ids because each
        // menu should be considered as top level destinations.
        mAppBarConfiguration = new AppBarConfiguration.Builder(R.id.nav_keys, R.id.nav_encrypt, R.id.nav_backup
        )
                .setDrawerLayout(drawer)
                .build();
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment);
        NavigationUI.setupActionBarWithNavController(this, navController, mAppBarConfiguration);
        NavigationUI.setupWithNavController(navigationView, navController);

        try
        {
          //  requestPermissionForReadExternalStorage();
            requestPermissionForWriteExternalStorage();
        }
        
        catch (Exception e)
        {
            System.out.println("Couldn't request Permission");
            e.printStackTrace();
        }
    }


    /**
     * Optionsmenu
     *
     * @param menu Das Menu
     * @return true/false
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.main, menu);
        return true;
    }

    /*
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle item selection
        switch (item.getItemId()) {
            case R.id.toolbar_settings:
              //  openSettings();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Mavigation
     *
     * @return Navigation
     */
    @Override
    public boolean onSupportNavigateUp() {
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment);
        return NavigationUI.navigateUp(navController, mAppBarConfiguration)
                || super.onSupportNavigateUp();
    }

    /**
     * Navigation | Selected field
     *
     * @param item Object
     * @return Navigationsobject
     */
    @Override
    public boolean onNavigationItemSelected(MenuItem item) {

        // Knows which navigation field was selected
        int id = item.getItemId();

        ft = getSupportFragmentManager().beginTransaction();

        if (id == R.id.nav_keys) {
            thisFrag = new KeyFragment();

            ft.add(R.id.nav_host_fragment, thisFrag, "findThisFragment")
                    .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
                    .addToBackStack(null)
                    .commit();

        } else if (id == R.id.nav_encrypt) {

            EncryptFragment encryptFrag = new EncryptFragment();

            ft.remove(thisFrag)
                    .add(R.id.nav_host_fragment, encryptFrag, "findThisFragment")
                    .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
                    .addToBackStack(null)
                    .commit();

        } else if (id == R.id.nav_backup) {

            BackupFragment thisFrag = new BackupFragment();

            ft.replace(R.id.nav_host_fragment, thisFrag, "findThisFragment")
                    .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
                    .addToBackStack(null)
                    .commit();

        }

        DrawerLayout drawer = findViewById(R.id.drawer_layout);
        drawer.closeDrawer(GravityCompat.START);
        return true;
    }

    /*
    private void openSettings() {
        ft = getSupportFragmentManager().beginTransaction();

        SettingsFragment settingsFrag = new SettingsFragment();

        ft.remove(thisFrag)
                .add(R.id.nav_host_fragment, settingsFrag, "findThisFragment")
                .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
                .addToBackStack(null)
                .commit();
    }*/

    /**
     * Navigates on other field
     */
    private void setNavigationViewListener() {
        NavigationView navigationView = findViewById(R.id.nav_view);
        navigationView.setNavigationItemSelectedListener(this);
    }

    /**
     * Asks for access to external memory (if SD-Card is needed)
     *
     * @throws Exception Unspecific exception
     */
    public void requestPermissionForWriteExternalStorage() {
        try
        {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    WRITE_STORAGE_PERMISSION_REQUEST_CODE);
        }

        catch (Exception e)
        {
            e.printStackTrace();
            throw e;
        }
    }
}