package com.reserve.mobile;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

// Shows the ranger's inbox entries as phone notifications; tapping one opens the Duty tab
final class RangerNotifier {

    static final String EXTRA_OPEN_DUTY = "com.reserve.mobile.OPEN_DUTY";

    private static final String CHANNEL_ASSIGNMENTS = "ranger_assignments";
    private static final String CHANNEL_UPDATES = "ranger_updates";

    private final Context context;

    RangerNotifier(Context context) {
        this.context = context.getApplicationContext();
        createChannels();
    }

    // Android 13 and later ask the user before an app may show notifications
    boolean needsPermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
    }

    void show(RangerNotification notification) {
        if (needsPermission()) {
            return;
        }
        // offers need an answer, so they use the loud channel; other updates arrive quietly
        boolean isOffer = notification.isNewOffer();
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, isOffer ? CHANNEL_ASSIGNMENTS : CHANNEL_UPDATES)
                .setSmallIcon(R.drawable.ic_duty)
                .setColor(0xFF0F3D2E)
                .setContentTitle(notification.getTitle())
                .setContentText(notification.getBody())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(notification.getBody()))
                .setPriority(isOffer ? NotificationCompat.PRIORITY_HIGH : NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(isOffer ? NotificationCompat.CATEGORY_CALL : NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(openDutyIntent());
        try {
            NotificationManagerCompat.from(context).notify((int) notification.getId(), builder.build());
        } catch (SecurityException exception) {
            // permission was revoked while the app was running
        }
    }

    void cancelAll() {
        NotificationManagerCompat.from(context).cancelAll();
    }

    // Helper methods
    private PendingIntent openDutyIntent() {
        Intent intent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_OPEN_DUTY, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel assignments = new NotificationChannel(CHANNEL_ASSIGNMENTS,
                context.getString(R.string.channel_assignments), NotificationManager.IMPORTANCE_HIGH);
        assignments.setDescription(context.getString(R.string.channel_assignments_description));
        NotificationChannel updates = new NotificationChannel(CHANNEL_UPDATES,
                context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_DEFAULT);
        updates.setDescription(context.getString(R.string.channel_updates_description));
        manager.createNotificationChannel(assignments);
        manager.createNotificationChannel(updates);
    }
}
