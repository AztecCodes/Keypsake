package com.aztec.pgpforandroid.ui;

import static com.aztec.pgpforandroid.ui.TestUtil.idle;
import static com.aztec.pgpforandroid.ui.TestUtil.waitFor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.aztec.pgpforandroid.MainActivity;
import com.aztec.pgpforandroid.PgpApp;
import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyType;
import com.aztec.pgpforandroid.crypto.PgpKeys;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Drives the real UI: navigation, background crypto, passphrase dialog and output. */
@RunWith(AndroidJUnit4.class)
public class AppFlowTest {

    @Before
    public void setUp() throws Exception {
        TestUtil.resetAppState();
    }

    private static final char[] PASS = "test passphrase".toCharArray();

    private static PgpApp app() {
        return ApplicationProvider.getApplicationContext();
    }

    private static Fragment currentFragment(MainActivity a) {
        NavHostFragment host = (NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host);
        return host.getChildFragmentManager().getPrimaryNavigationFragment();
    }

    private static NavController nav(MainActivity a) {
        return ((NavHostFragment) a.getSupportFragmentManager().findFragmentById(R.id.nav_host)).getNavController();
    }

    private static String recipientText(MainActivity a) {
        TextInputLayout layout = a.findViewById(R.id.recipient_layout);
        return layout.getEditText() == null ? "" : layout.getEditText().getText().toString();
    }

    @Test
    public void emptyKeyringShowsEmptyStateAndAllTabsOpen() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                waitFor(() -> a.findViewById(R.id.empty).getVisibility() == View.VISIBLE, "empty state");
                BottomNavigationView bottom = a.findViewById(R.id.bottom_nav);
                for (int id : new int[]{R.id.nav_text, R.id.nav_files, R.id.nav_sign, R.id.nav_keys}) {
                    bottom.setSelectedItemId(id);
                    idle();
                    assertEquals(id, nav(a).getCurrentDestination().getId());
                }
                // Detail screens hide the bottom navigation.
                nav(a).navigate(R.id.action_keys_to_create);
                idle();
                assertEquals(View.GONE, bottom.getVisibility());
                // Scanner screen must not crash without camera hardware.
                nav(a).popBackStack();
                nav(a).navigate(R.id.action_keys_to_scan);
                idle();
                assertEquals(R.id.scan, nav(a).getCurrentDestination().getId());
            });
        }
    }

    @Test
    public void generateKeyThroughTheForm() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                nav(a).navigate(R.id.action_keys_to_create);
                idle();
                ((EditText) a.findViewById(R.id.name)).setText("Form User");
                ((EditText) a.findViewById(R.id.email)).setText("form@example.org");
                ((EditText) a.findViewById(R.id.passphrase)).setText("short");
                ((EditText) a.findViewById(R.id.confirm)).setText("short");
                a.findViewById(R.id.generate).performClick();
                idle();
                // Validation: passphrase too short, nothing generated.
                assertEquals(R.id.create_key, nav(a).getCurrentDestination().getId());

                ((EditText) a.findViewById(R.id.passphrase)).setText("long enough passphrase");
                ((EditText) a.findViewById(R.id.confirm)).setText("long enough passphrase");
                a.findViewById(R.id.generate).performClick();
                waitFor(() -> nav(a).getCurrentDestination().getId() == R.id.key_details, "key details");
                waitFor(() -> ((TextView) a.findViewById(R.id.algorithm)).getText().length() > 0, "key info");
                assertEquals("Ed25519 / Cv25519", ((TextView) a.findViewById(R.id.algorithm)).getText().toString());
                assertEquals("Form User", ((TextView) a.findViewById(R.id.name)).getText().toString());
            });
        }
    }

    @Test
    public void keyListDetailsAndAnimatedQr() throws Exception {
        String fp = app().keys().addKeyPair(PgpKeys.generate("Rita Rsa <rita@example.org>", PASS, KeyType.RSA_3072, 0));
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                RecyclerView list = a.findViewById(R.id.list);
                waitFor(() -> list.getAdapter() != null && list.getAdapter().getItemCount() == 1, "key list");
                list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
                list.layout(0, 0, 1080, 1920);
                list.findViewHolderForAdapterPosition(0).itemView.performClick();
                idle();
                assertEquals(R.id.key_details, nav(a).getCurrentDestination().getId());
                waitFor(() -> ((TextView) a.findViewById(R.id.fingerprint)).getText().length() > 0, "details");
                assertEquals(fp.replace(" ", ""),
                        ((TextView) a.findViewById(R.id.fingerprint)).getText().toString().replace(" ", ""));

                a.findViewById(R.id.show_qr).performClick();
                idle();
                assertEquals(R.id.key_qr, nav(a).getCurrentDestination().getId());
                ImageView qr = a.findViewById(R.id.qr);
                waitFor(() -> qr.getDrawable() != null, "QR code");
                TextView part = a.findViewById(R.id.part);
                assertEquals(View.VISIBLE, part.getVisibility());
                assertTrue(part.getText().toString(), part.getText().toString().startsWith("Part 1 of "));
            });
        }
    }

    @Test
    public void encryptAndDecryptTextWithPassphraseDialog() throws Exception {
        app().keys().addKeyPair(PgpKeys.generate("Alice <alice@example.org>", PASS, KeyType.ED25519, 0));
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                ((BottomNavigationView) a.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_text);
                idle();
                EditText input = a.findViewById(R.id.input);
                TextView output = a.findViewById(R.id.output_text);
                waitFor(() -> !recipientText(a).isEmpty(), "recipient");

                input.setText("Hello from the test ✓");
                a.findViewById(R.id.encrypt).performClick();
                waitFor(() -> output.getText().toString().startsWith("-----BEGIN PGP MESSAGE-----"), "encrypted output");
                String armored = output.getText().toString();

                input.setText(armored);
                a.findViewById(R.id.decrypt).performClick();
                Fragment text = currentFragment(a);
                waitFor(() -> text.getChildFragmentManager().findFragmentByTag("text_decrypt") != null, "passphrase dialog");
                idle();
                DialogFragment df = (DialogFragment) text.getChildFragmentManager().findFragmentByTag("text_decrypt");
                Dialog dialog = df.getDialog();
                assertNotNull(dialog);
                ((EditText) dialog.findViewById(R.id.passphrase)).setText(new String(PASS));
                ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
                waitFor(() -> output.getText().toString().equals("Hello from the test ✓"), "decrypted output");
                TextView status = a.findViewById(R.id.status_text);
                assertTrue(status.getText().toString().contains("not signed"));
            });
        }
    }

    @Test
    public void wrongPassphraseShowsErrorAndKeepsInput() throws Exception {
        app().keys().addKeyPair(PgpKeys.generate("Bob <bob@example.org>", PASS, KeyType.ED25519, 0));
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                ((BottomNavigationView) a.findViewById(R.id.bottom_nav)).setSelectedItemId(R.id.nav_text);
                idle();
                EditText input = a.findViewById(R.id.input);
                TextView output = a.findViewById(R.id.output_text);
                waitFor(() -> !recipientText(a).isEmpty(), "recipient");
                input.setText("secret");
                a.findViewById(R.id.encrypt).performClick();
                waitFor(() -> output.getText().toString().startsWith("-----BEGIN PGP MESSAGE-----"), "encrypted");
                input.setText(output.getText());
                a.findViewById(R.id.decrypt).performClick();
                Fragment text = currentFragment(a);
                waitFor(() -> text.getChildFragmentManager().findFragmentByTag("text_decrypt") != null, "dialog");
                idle();
                Dialog dialog = ((DialogFragment) text.getChildFragmentManager().findFragmentByTag("text_decrypt")).getDialog();
                ((EditText) dialog.findViewById(R.id.passphrase)).setText("wrong");
                ((AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
                waitFor(() -> a.findViewById(com.google.android.material.R.id.snackbar_text) != null, "error snackbar");
                assertEquals("Wrong passphrase",
                        ((TextView) a.findViewById(com.google.android.material.R.id.snackbar_text)).getText().toString());
                assertTrue(input.getText().toString().startsWith("-----BEGIN PGP MESSAGE-----"));
            });
        }
    }
}
