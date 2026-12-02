package com.aztec.pgpforandroid;

import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.aztec.pgpforandroid.databinding.ActivityMainBinding;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Single activity hosting all screens; top-level screens are reached via bottom navigation. */
public class MainActivity extends AppCompatActivity {

    private static final Set<Integer> TOP_LEVEL = new HashSet<>(Arrays.asList(
            R.id.nav_keys, R.id.nav_text, R.id.nav_files, R.id.nav_sign));

    private ActivityMainBinding binding;
    private NavController navController;
    private boolean topLevel = true;
    private boolean imeVisible;
    private Insets systemBars = Insets.NONE;
    private int imeBottom;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host);
        navController = host.getNavController();
        AppBarConfiguration config = new AppBarConfiguration.Builder(TOP_LEVEL).build();
        NavigationUI.setupActionBarWithNavController(this, navController, config);
        NavigationUI.setupWithNavController(binding.bottomNav, navController);

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            topLevel = TOP_LEVEL.contains(destination.getId());
            updateChrome();
        });

        // Edge-to-edge: the app bar pads the status bar, the bottom navigation pads the
        // navigation bar. When the bottom navigation is hidden (detail screens, keyboard open)
        // the content area takes over the bottom inset.
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            v.setPadding(systemBars.left, 0, systemBars.right, 0);
            updateChrome();
            return new WindowInsetsCompat.Builder(insets)
                    .setInsets(WindowInsetsCompat.Type.systemBars(),
                            Insets.of(0, systemBars.top, 0, systemBars.bottom))
                    .build();
        });
    }

    private void updateChrome() {
        boolean showNav = topLevel && !imeVisible;
        binding.bottomNav.setVisibility(showNav ? View.VISIBLE : View.GONE);
        int bottom = imeVisible ? imeBottom : (showNav ? 0 : systemBars.bottom);
        binding.navHost.setPadding(0, 0, 0, bottom);
    }

    @Override
    public boolean onSupportNavigateUp() {
        return navController.navigateUp() || super.onSupportNavigateUp();
    }
}
