package com.xingxi.shousuiji;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

public final class ReminderScheduler {
    private static final int REQ = 1001;

    private ReminderScheduler() {
    }

    public static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ,
                new Intent(ctx, ReminderReceiver.class).setAction(ReminderReceiver.ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);

        String value = Prefs.remind(ctx);
        if (Prefs.REMIND_OFF.equals(value)) return;

        int hour = 22;
        int minute = 30;
        if (Prefs.REMIND_2300.equals(value)) {
            hour = 23;
            minute = 0;
        }

        LocalDate today = LocalDate.now();
        LocalDateTime when = LocalDateTime.of(today, LocalTime.of(hour, minute));
        LocalDateTime now = LocalDateTime.now();
        if (!when.isAfter(now)) {
            when = when.plusDays(1);
        }

        long at = when.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        PendingIntent show = PendingIntent.getActivity(ctx, 1003,
                new Intent(ctx, MainActivity.class).setFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setAlarm(am, at, pi, show);
    }

    public static boolean canScheduleExact(Context ctx) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    public static void scheduleNote(Context ctx, NoteDb.Note note) {
        if (note == null || note.done || note.remindAt <= 0L) return;
        long now = System.currentTimeMillis();
        if (note.remindAt <= now) return;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = notePendingIntent(ctx, note.id, note.day, note.text);
        am.cancel(pi);
        PendingIntent show = PendingIntent.getActivity(ctx,
                5000 + (int) (note.id % 100000000L),
                new Intent(ctx, MainActivity.class)
                        .putExtra("open_day", note.day)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setAlarm(am, note.remindAt, pi, show);
    }

    public static void cancelNote(Context ctx, long noteId) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = notePendingIntent(ctx, noteId, "", "");
        am.cancel(pi);
        pi.cancel();
    }

    public static void rescheduleAllNotes(Context ctx) {
        NoteDb db = new NoteDb(ctx);
        List<NoteDb.Note> notes = db.futureReminders(System.currentTimeMillis());
        db.close();
        for (NoteDb.Note n : notes) scheduleNote(ctx, n);
    }

    private static PendingIntent notePendingIntent(Context ctx, long noteId, String day, String text) {
        Intent intent = new Intent(ctx, NoteReminderReceiver.class)
                .setAction(NoteReminderReceiver.ACTION)
                .putExtra("note_id", noteId)
                .putExtra("day", day)
                .putExtra("text", text);
        int requestCode = 5000 + (int) (noteId % 100000000L);
        return PendingIntent.getBroadcast(ctx, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void setAlarm(AlarmManager am, long at, PendingIntent operation, PendingIntent show) {
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation);
            return;
        }
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), operation);
        } catch (Exception e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation);
        }
    }
}
