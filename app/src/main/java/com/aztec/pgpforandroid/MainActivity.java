package com.aztec.pgpforandroid;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.aztec.pgpforandroid.databinding.ActivityMainBinding;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Single activity hosting all screens (Navigation component). Top-level screens are reached via
 * the bottom navigation; settings via the toolbar menu.
 */
public class MainActivity extends AppCompatActivity {

    private static final Set<Integer> TOP_LEVEL = new HashSet<>(Arrays.asList(
            R.id.nav_keys, R.id.nav_text, R.id.nav_files, R.id.nav_sign));

    private ActivityMainBinding binding;
    private NavController navController;
    private boolean topLevel = true;
    private boolean imeVisible;
    private Insets systemBars = Insets.NONE;
    private int imeBottom;

    /** {@inheritDoc} Sets up edge-to-edge layout, navigation and the toolbar menu. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host);
        navController = host.getNavController();
        NavigationUI.setupActionBarWithNavController(this, navController,
                new AppBarConfiguration.Builder(TOP_LEVEL).build());
        NavigationUI.setupWithNavController(binding.bottomNav, navController);
        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            topLevel = TOP_LEVEL.contains(destination.getId());
            updateChrome();
            invalidateOptionsMenu();
        });

        addMenuProvider(new SettingsMenu(), this);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> onInsets(v, insets));
    }

    /**
     * Edge-to-edge: the app bar pads the status bar, the bottom navigation pads the navigation
     * bar. When the bottom navigation is hidden (detail screens, keyboard open) the content area
     * takes over the bottom inset.
     *
     * @param root   root view
     * @param insets window insets
     * @return insets for the children (horizontal insets consumed here)
     */
    private WindowInsetsCompat onInsets(View root, WindowInsetsCompat insets) {
        systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
        imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        root.setPadding(systemBars.left, 0, systemBars.right, 0);
        updateChrome();
        return new WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, systemBars.top, 0, systemBars.bottom))
                .build();
    }

    /** Shows the bottom navigation only on top-level screens without keyboard. */
    private void updateChrome() {
        boolean showNav = topLevel && !imeVisible;
        binding.bottomNav.setVisibility(showNav ? View.VISIBLE : View.GONE);
        int bottom = imeVisible ? imeBottom : (showNav ? 0 : systemBars.bottom);
        binding.navHost.setPadding(0, 0, 0, bottom);
    }

    /** {@inheritDoc} */
    @Override
    public boolean onSupportNavigateUp() {
        return navController.navigateUp() || super.onSupportNavigateUp();
    }

    /** Toolbar overflow menu with the "Settings" entry (top-level screens only). */
    private final class SettingsMenu implements MenuProvider {

        /** {@inheritDoc} */
        @Override
        public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
            inflater.inflate(R.menu.main, menu);
        }

        /** {@inheritDoc} */
        @Override
        public void onPrepareMenu(@NonNull Menu menu) {
            NavDestination current = navController.getCurrentDestination();
            menu.findItem(R.id.action_settings).setVisible(current == null || TOP_LEVEL.contains(current.getId()));
        }

        /** {@inheritDoc} */
        @Override
        public boolean onMenuItemSelected(@NonNull MenuItem item) {
            if (item.getItemId() != R.id.action_settings) return false;
            navController.navigate(R.id.settings);
            return true;
        }
    }
}
