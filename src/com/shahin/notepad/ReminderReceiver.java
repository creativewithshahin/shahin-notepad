package com.shahin.notepad;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL = "note_reminders";

    @Override public void onReceive(Context c, Intent intent) {
        String title = intent.getStringExtra("title");
        long id = intent.getLongExtra("note_id", 0);
        NotificationManager nm = (NotificationManager)
                c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Note reminders", NotificationManager.IMPORTANCE_HIGH));
        Intent open = new Intent(c, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_note", id);
        PendingIntent pi = PendingIntent.getActivity(c, (int) id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("⏰ " + (title == null || title.isEmpty() ? "Note reminder" : title))
                .setContentText("Shahin Notes reminder")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try { nm.notify((int) (1000 + id), n); } catch (SecurityException ignored) {}
    }
}
