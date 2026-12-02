package com.aztec.pgpforandroid.ui.common;

import android.content.Context;
import android.text.format.DateUtils;
import android.text.format.Formatter;

import java.util.Date;

/** Locale-aware formatting of dates and sizes. */
public final class Formats {

    /** Not instantiable. */
    private Formats() {
    }

    /**
     * Formats a date without time.
     *
     * @param context context with the current locale
     * @param date    a date
     * @return e.g. "2 December 2026" in the app language
     */
    public static String date(Context context, Date date) {
        return DateUtils.formatDateTime(context, date.getTime(),
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR);
    }

    /**
     * Formats a date with time.
     *
     * @param context context with the current locale
     * @param date    a date
     * @return date and time in the app language
     */
    public static String dateTime(Context context, Date date) {
        return DateUtils.formatDateTime(context, date.getTime(),
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR | DateUtils.FORMAT_SHOW_TIME);
    }

    /**
     * Formats a file size.
     *
     * @param context context with the current locale
     * @param bytes   size in bytes, negative if unknown
     * @return e.g. "1.2 MB", or an empty string if unknown
     */
    public static String size(Context context, long bytes) {
        return bytes < 0 ? "" : Formatter.formatShortFileSize(context, bytes);
    }
}
