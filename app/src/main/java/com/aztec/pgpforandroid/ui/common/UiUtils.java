package com.aztec.pgpforandroid.ui.common;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.PersistableBundle;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;

import com.aztec.pgpforandroid.R;
import com.aztec.pgpforandroid.crypto.KeyInfo;
import com.aztec.pgpforandroid.crypto.SignatureResult;
import com.aztec.pgpforandroid.databinding.ViewSignatureStatusBinding;
import com.google.android.material.snackbar.Snackbar;

import android.content.res.ColorStateList;

import java.util.Date;

/** Small UI helpers shared by the screens. */
public final class UiUtils {

    private UiUtils() {
    }

    public static void snackbar(Fragment fragment, CharSequence text) {
        View root = fragment.getView();
        if (root == null) return;
        Snackbar bar = Snackbar.make(root, text, text.length() > 60 ? Snackbar.LENGTH_LONG : Snackbar.LENGTH_SHORT);
        View nav = fragment.requireActivity().findViewById(R.id.bottom_nav);
        if (nav != null && nav.getVisibility() == View.VISIBLE) bar.setAnchorView(nav);
        bar.show();
    }

    /** Copies text; sensitive content is flagged so the keyboard/clipboard preview hides it. */
    public static void copy(Fragment fragment, String label, String text, boolean sensitive) {
        ClipboardManager cm = ContextCompat.getSystemService(fragment.requireContext(), ClipboardManager.class);
        if (cm == null) return;
        ClipData clip = ClipData.newPlainText(label, text);
        if (sensitive) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(Build.VERSION.SDK_INT >= 33
                    ? ClipDescription.EXTRA_IS_SENSITIVE : "android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(extras);
        }
        cm.setPrimaryClip(clip);
        // Android 13+ shows its own confirmation.
        if (Build.VERSION.SDK_INT < 33) snackbar(fragment, fragment.getString(R.string.copied));
    }

    @Nullable
    public static String clipboardText(Context context) {
        ClipboardManager cm = ContextCompat.getSystemService(context, ClipboardManager.class);
        if (cm == null || !cm.hasPrimaryClip()) return null;
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return null;
        CharSequence text = clip.getItemAt(0).coerceToText(context);
        return text == null ? null : text.toString();
    }

    public static void shareText(Fragment fragment, String subject, String text) {
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text);
        fragment.startActivity(Intent.createChooser(send, null));
    }

    /** Display name of a content URI (e.g. "photo.jpg"). */
    public static String fileName(Context context, Uri uri) {
        try (Cursor c = context.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) return c.getString(0);
        } catch (RuntimeException ignored) {
            // fall through
        }
        String last = uri.getLastPathSegment();
        return last != null ? last : "file";
    }

    /** File size in a human readable form, or an empty string if unknown. */
    public static String fileSize(Context context, Uri uri) {
        try (Cursor c = context.getContentResolver().query(uri,
                new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) {
                return Formatter.formatShortFileSize(context, c.getLong(0));
            }
        } catch (RuntimeException ignored) {
            // unknown size
        }
        return "";
    }

    /** Removes a document created for output when the operation failed. */
    public static void deleteQuietly(Context context, Uri uri) {
        try {
            DocumentsContract.deleteDocument(context.getContentResolver(), uri);
        } catch (Exception ignored) {
            // best effort
        }
    }

    /** Strips .pgp/.gpg/.asc from an encrypted file's name. */
    public static String decryptedName(String encryptedName) {
        String lower = encryptedName.toLowerCase(java.util.Locale.ROOT);
        for (String ext : new String[]{".pgp", ".gpg", ".asc"}) {
            if (lower.endsWith(ext) && encryptedName.length() > ext.length()) {
                return encryptedName.substring(0, encryptedName.length() - ext.length());
            }
        }
        return encryptedName + ".decrypted";
    }

    public static String date(Context context, Date date) {
        return DateUtils.formatDateTime(context, date.getTime(),
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR);
    }

    /** Shows a signature verification result in the shared status card. */
    public static void bindSignature(ViewSignatureStatusBinding b, @Nullable SignatureResult r) {
        if (r == null) {
            b.getRoot().setVisibility(View.GONE);
            return;
        }
        Context c = b.getRoot().getContext();
        b.getRoot().setVisibility(View.VISIBLE);
        int icon;
        int bg;
        int fg;
        String text;
        String signer = r.signer != null ? r.signer : (r.keyId != null ? r.keyId : "?");
        switch (r.status) {
            case VALID:
                icon = r.signerKeyNotValid ? R.drawable.ic_error : R.drawable.ic_check_circle;
                bg = r.signerKeyNotValid ? R.color.md_warning_container : R.color.md_success_container;
                fg = r.signerKeyNotValid ? R.color.md_on_warning_container : R.color.md_on_success_container;
                text = c.getString(r.signerKeyNotValid ? R.string.sig_valid_warning : R.string.sig_valid, signer);
                break;
            case INVALID:
                icon = R.drawable.ic_error;
                bg = R.color.md_error_container;
                fg = R.color.md_on_error_container;
                text = c.getString(R.string.sig_invalid);
                break;
            case UNKNOWN_KEY:
                icon = R.drawable.ic_help;
                bg = R.color.md_warning_container;
                fg = R.color.md_on_warning_container;
                text = c.getString(R.string.sig_unknown, r.keyId != null ? r.keyId : "?");
                break;
            default:
                icon = R.drawable.ic_help;
                bg = R.color.md_surface_container_highest;
                fg = R.color.md_on_surface_variant;
                text = c.getString(R.string.sig_none);
                break;
        }
        if (r.signedAt != null && r.status == SignatureResult.Status.VALID) {
            text = text + "\n" + c.getString(R.string.sig_date,
                    DateUtils.formatDateTime(c, r.signedAt.getTime(),
                            DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR | DateUtils.FORMAT_SHOW_TIME));
        }
        if (r.signerFingerprint != null) {
            text = text + "\n" + KeyInfo.formatFingerprint(r.signerFingerprint);
        }
        b.getRoot().setCardBackgroundColor(ContextCompat.getColor(c, bg));
        b.statusIcon.setImageResource(icon);
        ImageViewCompat.setImageTintList(b.statusIcon, ColorStateList.valueOf(ContextCompat.getColor(c, fg)));
        b.statusText.setTextColor(ContextCompat.getColor(c, fg));
        b.statusText.setText(text);
    }
}
