package com.aztec.pgpforandroid.ui.settings;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.data.settings.SettingsRepository;

import java.util.List;

/**
 * Settings screen: app language, theme and version info. Uses the AndroidX Preference library;
 * changes are applied through {@link SettingsRepository}.
 */
public class SettingsFragment extends PreferenceFragmentCompat {

    private static final String KEY_VERSION = "version";

    /** Creates the SettingsFragment; fragments need a public no-argument constructor. */
    public SettingsFragment() {
    }

    /**
     * @param savedInstanceState saved state
     * @param rootKey            preference screen key (unused)
     */
    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        SettingsRepository settings = PgpApp.container(requireContext()).settings;
        // Store preferences in the same file SettingsRepository reads.
        getPreferenceManager().setSharedPreferencesName("settings");
        setPreferencesFromResource(R.xml.preferences, rootKey);
        setUpLanguage(settings);
        setUpTheme(settings);
        Preference version = findPreference(KEY_VERSION);
        if (version != null) version.setSummary(versionName());
    }

    /**
     * Fills the language list with each language's own name and applies changes.
     *
     * @param settings settings repository
     */
    private void setUpLanguage(SettingsRepository settings) {
        ListPreference language = findPreference(SettingsRepository.KEY_LANGUAGE);
        if (language == null) return;
        List<String> tags = SettingsRepository.LANGUAGES;
        CharSequence[] names = new CharSequence[tags.size()];
        for (int i = 0; i < tags.size(); i++) {
            String name = SettingsRepository.nativeName(tags.get(i));
            names[i] = name != null ? name : getString(R.string.settings_language_system);
        }
        language.setEntries(names);
        language.setEntryValues(tags.toArray(new CharSequence[0]));
        String current = settings.getLanguage();
        language.setValue(tags.contains(current) ? current : "");
        language.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        language.setOnPreferenceChangeListener((pref, value) -> {
            settings.setLanguage((String) value); // recreates the activity in the new language
            return true;
        });
    }

    /**
     * Shows the stored theme and applies changes immediately.
     *
     * @param settings settings repository
     */
    private void setUpTheme(SettingsRepository settings) {
        ListPreference theme = findPreference(SettingsRepository.KEY_THEME);
        if (theme == null) return;
        theme.setValue(settings.getTheme().name());
        theme.setOnPreferenceChangeListener((pref, value) -> {
            settings.setTheme(SettingsRepository.Theme.valueOf((String) value));
            return true;
        });
    }

    /**
     * @return the app's version name, e.g. "2.1"
     */
    private String versionName() {
        try {
            PackageInfo info = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0);
            return info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }
}
