package com.example.englishvocabularyapp.ui.user;

import android.app.*;
import android.content.*;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import com.example.englishvocabularyapp.MainActivity;
import com.example.englishvocabularyapp.R;
import java.util.Calendar;
import java.util.TimeZone;

public class SangReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL = "daily_learning";
    static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("sang_reminders", Context.MODE_PRIVATE);
    }
    static void schedule(Context context) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        PendingIntent event = PendingIntent.getBroadcast(context, 80,
                new Intent(context, SangReminderReceiver.class).setAction("sang.reminder"),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.cancel(event);
        SharedPreferences prefs = settings(context);
        if (!prefs.getBoolean("enabled", false)) return;
        long when = nextReminderAt(System.currentTimeMillis(), TimeZone.getDefault(),
                prefs.getInt("hour", 19), prefs.getInt("minute", 0));
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, event);
    }

    static long nextReminderAt(long now, TimeZone zone, int hour, int minute) {
        Calendar day = Calendar.getInstance(zone);
        day.setTimeInMillis(now);
        long today = atTime((Calendar) day.clone(), hour, minute);
        if (today > now) return today;
        day.add(Calendar.DAY_OF_YEAR, 1);
        return atTime(day, hour, minute);
    }

    private static long atTime(Calendar day, int hour, int minute) {
        day.set(Calendar.HOUR_OF_DAY, hour);
        day.set(Calendar.MINUTE, minute);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        return day.getTimeInMillis();
    }

    static NotificationManager channel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
                new NotificationChannel(CHANNEL, context.getString(R.string.reminders_title),
                        NotificationManager.IMPORTANCE_DEFAULT));
        return manager;
    }

    static boolean canDeliver(Context context) {
        NotificationManager manager = channel(context);
        if (!manager.areNotificationsEnabled() || (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED)) return false;
        if (Build.VERSION.SDK_INT < 26) return true;
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    @Override public void onReceive(Context context, Intent intent) {
        if ("sang.reminder".equals(intent.getAction()) && settings(context).getBoolean("enabled", false)
                && canDeliver(context)) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            PendingIntent open = PendingIntent.getActivity(context, 81, new Intent(context, MainActivity.class),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            manager.notify(82, new NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notifications).setContentTitle(context.getString(R.string.sang_reminder_notice_title))
                    .setContentText(context.getString(R.string.sang_reminder_notice_body))
                    .setContentIntent(open).setAutoCancel(true).build());
        }
        schedule(context);
    }
}
