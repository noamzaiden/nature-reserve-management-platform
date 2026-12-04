package com.reserve.mobile;

import android.content.Context;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

// Parses the ISO-8601 timestamps sent by the backend, which are always in UTC
final class TimeUtils {

    private static final String ISO_SECONDS_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";
    private static final int ISO_SECONDS_LENGTH = 19;

    private TimeUtils() {
    }

    // returns -1 when the value cannot be read
    static long parseServerTimeMillis(String value) {
        if (value == null || value.length() < ISO_SECONDS_LENGTH) {
            return -1L;
        }

        SimpleDateFormat format = new SimpleDateFormat(ISO_SECONDS_PATTERN, Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            long millis = format.parse(value.substring(0, ISO_SECONDS_LENGTH)).getTime();
            return millis - readOffsetMillis(value);
        } catch (ParseException exception) {
            return -1L;
        }
    }

    // "Just now", "5 min ago", "3 h ago" or "2 d ago"
    static String formatAge(Context context, long millis) {
        long minutes = Math.max(0L, (System.currentTimeMillis() - millis) / 60000L);
        if (minutes < 1L) {
            return context.getString(R.string.time_now);
        }
        if (minutes < 60L) {
            return context.getString(R.string.time_minutes, (int) minutes);
        }
        if (minutes < 1440L) {
            return context.getString(R.string.time_hours, (int) (minutes / 60L));
        }
        return context.getString(R.string.time_days, (int) (minutes / 1440L));
    }

    // Helper methods
    private static long readOffsetMillis(String value) {
        int signIndex = Math.max(value.lastIndexOf('+'), value.lastIndexOf('-'));
        if (value.endsWith("Z") || signIndex < ISO_SECONDS_LENGTH) {
            return 0L;
        }

        String offset = value.substring(signIndex + 1).replace(":", "");
        if (offset.length() < 4) {
            return 0L;
        }
        try {
            int hours = Integer.parseInt(offset.substring(0, 2));
            int minutes = Integer.parseInt(offset.substring(2, 4));
            long millis = (hours * 60L + minutes) * 60000L;
            return value.charAt(signIndex) == '-' ? -millis : millis;
        } catch (NumberFormatException exception) {
            return 0L;
        }
    }
}
