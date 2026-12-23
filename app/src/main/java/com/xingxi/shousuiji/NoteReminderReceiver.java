package com.xingxi.shousuiji;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

public class NoteReminderReceiver extends BroadcastReceiver {
    public static final String ACTION = "com.xingxi.shousuiji.NOTE_REMIND";
    private static final String CHANNEL = "notes_alarm";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION.equals(intent.getAction())) return;
        long noteId = intent.getLongExtra("note_id", 0L);
        String day = intent.getStringExtra("day");
        String text = intent.getStringExtra("text");
        if (noteId <= 0L || day == null || text == null) return;

        NoteDb db = new NoteDb(context);
        boolean valid = false;
        for (NoteDb.Note n : db.byDay(day)) {
            if (n.id == noteId && !n.done && n.remindAt > 0L) {
                valid = true;
                text = n.text;
                break;
            }
        }
        db.close();
        if (!valid) return;

        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel channel = new NotificationChannel(CHANNEL, L10n.tr("记录提醒"), NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(L10n.tr("随手记里写了时间后自动提醒"));
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sound != null) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            channel.setSound(sound, attrs);
        }
        channel.enableVibration(true);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(channel);

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("open_day", day);
        PendingIntent pi = PendingIntent.getActivity(context, 3002, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(L10n.tr("时间到了"))
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .build();
        nm.notify(3000 + (int) (noteId % 100000L), n);
    }
}
