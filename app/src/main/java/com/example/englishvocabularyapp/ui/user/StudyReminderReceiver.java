package com.example.englishvocabularyapp.ui.user;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import com.example.englishvocabularyapp.MainActivity;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.Calendar;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

public class StudyReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL = "daily_learning";
    private static final String SETTINGS_UID = "uid";

    static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("sang_reminders", Context.MODE_PRIVATE);
    }

    public static void syncFromCloud(Context context, String uid) {
        Context app = context.getApplicationContext();
        if (uid == null) {
            clearSettings(app);
            return;
        }

        SharedPreferences prefs = settings(app);
        if (!uid.equals(prefs.getString(SETTINGS_UID, null))) {
            cancel(app);
            prefs.edit()
                    .putString(SETTINGS_UID, uid)
                    .putBoolean("enabled", false)
                    .putInt("hour", 19)
                    .putInt("minute", 0)
                    .apply();
        }
        int version = prefs.getInt("changeVersion", 0);
        String[] path = LearningData.key(LearningData.PREFERENCES, "reminder").split("/", 2);
        FirebaseManager firebase = FirebaseManager.getInstance();
        firebase.getFirestore().collection(Constants.COLLECTION_USERS).document(uid)
                .collection(path[0]).document(path[1]).get()
                .addOnSuccessListener(document -> {
                    if (!uid.equals(firebase.getCurrentUid())
                            || prefs.getInt("changeVersion", 0) != version) return;
                    applyCloudSettings(app, prefs, uid, document);
                })
                .addOnFailureListener(error -> {
                    if (!uid.equals(firebase.getCurrentUid())
                            || prefs.getInt("changeVersion", 0) != version) return;
                    Log.e("StudyReminder", "Could not sync reminder settings", error);
                    cancel(app);
                    prefs.edit().putBoolean("enabled", false).apply();
                });
    }

    private static void applyCloudSettings(Context context, SharedPreferences prefs,
            String uid, DocumentSnapshot document) {
        Object cloudHour = document.get("hour");
        Object cloudMinute = document.get("minute");
        int hour = cloudHour instanceof Number
                && ((Number) cloudHour).intValue() >= 0 && ((Number) cloudHour).intValue() <= 23
                ? ((Number) cloudHour).intValue() : 19;
        int minute = cloudMinute instanceof Number
                && ((Number) cloudMinute).intValue() >= 0 && ((Number) cloudMinute).intValue() <= 59
                ? ((Number) cloudMinute).intValue() : 0;
        prefs.edit()
                .putString(SETTINGS_UID, uid)
                .putBoolean("enabled", document.exists() && Boolean.TRUE.equals(document.get("enabled")))
                .putInt("hour", hour)
                .putInt("minute", minute)
                .apply();
        schedule(context);
    }

    public static void clearSettings(Context context) {
        cancel(context);
        SharedPreferences prefs = settings(context);
        prefs.edit()
                .remove(SETTINGS_UID)
                .putBoolean("enabled", false)
                .putInt("changeVersion", prefs.getInt("changeVersion", 0) + 1)
                .apply();
    }

    static boolean canScheduleExactAlarms(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        return manager != null && manager.canScheduleExactAlarms();
    }

    static void cancel(Context context) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (manager == null) return;
        PendingIntent event = PendingIntent.getBroadcast(context, 80,
                new Intent(context, LearningReminderReceiver.class).setAction("sang.reminder"),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.cancel(event);
    }

    static void schedule(Context context) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (manager == null) return;
        PendingIntent event = PendingIntent.getBroadcast(context, 80,
                new Intent(context, LearningReminderReceiver.class).setAction("sang.reminder"),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.cancel(event);
        SharedPreferences prefs = settings(context);
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null || !uid.equals(prefs.getString(SETTINGS_UID, null))
                || !prefs.getBoolean("enabled", false)) return;
        long when = nextReminderAt(System.currentTimeMillis(), TimeZone.getDefault(),
                prefs.getInt("hour", 19), prefs.getInt("minute", 0));
        if (canScheduleExactAlarms(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, event);
                return;
            } catch (SecurityException error) {
                Log.w("StudyReminder", "Exact alarm permission was revoked", error);
            }
        }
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
        String uid = FirebaseManager.getInstance().getCurrentUid();
        SharedPreferences prefs = settings(context);
        if (!"sang.reminder".equals(intent == null ? null : intent.getAction())) {
            if (uid == null) {
                clearSettings(context);
            } else {
                if (uid.equals(prefs.getString(SETTINGS_UID, null))) schedule(context);
                else cancel(context);
                syncFromCloud(context, uid);
            }
            return;
        }

        if (uid != null && uid.equals(prefs.getString(SETTINGS_UID, null))
                && prefs.getBoolean("enabled", false) && canDeliver(context)) {
            String date = StudyClock.date(System.currentTimeMillis());
            Constraints constraints = new Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build();
            OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(DailyGoalReminderWorker.class)
                    .setConstraints(constraints)
                    .setInputData(new Data.Builder().putString("uid", uid).putString("date", date).build())
                    .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL,
                            1, TimeUnit.MINUTES)
                    .build();
            WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork(
                    "daily_goal_reminder_" + uid + "_" + date,
                    ExistingWorkPolicy.KEEP, request);
        }
        schedule(context);
    }

    static void notifyReminder(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        PendingIntent open = PendingIntent.getActivity(context, 81,
                new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(82, new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(context.getString(R.string.study_reminder_notice_title))
                .setContentText(context.getString(R.string.study_reminder_notice_body))
                .setContentIntent(open)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .build());
    }
}
