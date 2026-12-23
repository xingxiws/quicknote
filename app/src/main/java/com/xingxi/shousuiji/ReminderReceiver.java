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
import android.os.Build;

import java.time.LocalDate;
import java.util.List;

public class ReminderReceiver extends BroadcastReceiver {
    public static final String ACTION = "com.xingxi.shousuiji.REMIND";
    private static final String CHANNEL = "daily";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION.equals(intent.getAction())) return;

        String today = LocalDate.now().toString();
        NoteDb db = new NoteDb(context);
        List<NoteDb.Note> notes = db.byDay(today);
        db.close();

        if (!Prefs.REMIND_OFF.equals(Prefs.remind(context))) {
            if (notes.isEmpty()) {
                notify(context, 1, L10n.tr("今天还没记"), L10n.tr("睡前写一句，或者直接说出来。"), false);
            } else {
                long latest = 0;
                int undone = 0;
                for (NoteDb.Note n : notes) {
                    if (n.ts > latest) latest = n.ts;
                    if (!n.done) undone++;
                }
                if (!Prefs.summarySeen(context, today, latest)) {
                    String text = L10n.tr("记了 ") + notes.size() + L10n.tr(" 条，")
                            + (undone > 0 ? L10n.tr("待完成 ") + undone + L10n.tr(" 条，点开看看。") : L10n.tr("都办完了，点开看看。"));
                    notify(context, 2, L10n.tr("今日总结"), text, true);
                }
            }
        }

        ReminderScheduler.schedule(context);
    }

    private void notify(Context context, int id, String title, String text, boolean openSummary) {
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel channel = new NotificationChannel(CHANNEL, L10n.tr("每日提醒"), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(L10n.tr("晚上提醒记一笔、看总结"));
        nm.createNotificationChannel(channel);

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (openSummary) open.putExtra("open_summary", true);
        PendingIntent pi = PendingIntent.getActivity(context, 1002, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        nm.notify(id, n);
    }
}
