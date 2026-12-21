package com.example.englishvocabularyapp.ui.user;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.example.englishvocabularyapp.R;

final class SystemNotifier {
    static final String CHANNEL_ID = "app_notifications";
    private static final String CHANNEL_NAME = "Thông báo học tập";
    private static final String CHANNEL_DESC = "Nhắc nhở ôn tập, từ vựng mới, từ hay sai và mục tiêu hằng ngày";

    private SystemNotifier() {}

    static NotificationManager ensureChannel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel existing = manager.getNotificationChannel(CHANNEL_ID);
            if (existing == null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription(CHANNEL_DESC);
                manager.createNotificationChannel(channel);
            }
        }
        return manager;
    }

    static boolean canPost(Context context) {
        NotificationManager manager = ensureChannel(context);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = manager.getNotificationChannel(CHANNEL_ID);
            return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    static void notifyItem(Context context, NotificationInbox.Item item) {
        if (context == null || item == null) return;
        if (!canPost(context)) return;
        NotificationManager manager = ensureChannel(context);
        if (manager == null) return;

        Intent target = targetIntent(context, item.type);
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int notifId = 1000 + (item.id.hashCode() & 0x0FFFFFFF);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, notifId, target,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(item.title)
                .setContentText(item.message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(item.message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        manager.notify(notifId, builder.build());
    }

    private static Intent targetIntent(Context context, String type) {
        if (type == null) return new Intent(context, LearningNotificationsActivity.class);
        switch (type) {
            case NotificationInbox.TYPE_DUE:
                return VocabularyReviewActivity.intent(context, VocabularyReviewActivity.MODE_DUE);
            case NotificationInbox.TYPE_GOAL:
                return new Intent(context, LearningProgressActivity.class);
            case NotificationInbox.TYPE_TOPIC:
                return new Intent(context, TopicsActivity.class);
            case NotificationInbox.TYPE_WOTD:
                return DailyVocabularyActivity.intent(context);
            default:
                return new Intent(context, LearningNotificationsActivity.class);
        }
    }
}
