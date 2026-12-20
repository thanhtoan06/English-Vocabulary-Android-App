package com.example.englishvocabularyapp.ui.user;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

public final class NotificationSyncScheduler {
    private static final String WORK_NAME = "notification_background_sync";

    private NotificationSyncScheduler() {}

    public static void updateForAccount(Context context, String uid) {
        WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());
        if (uid == null) {
            workManager.cancelUniqueWork(WORK_NAME);
            return;
        }

        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                NotificationSyncWorker.class, 1, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL,
                        1, TimeUnit.MINUTES)
                .build();
        workManager.enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.REPLACE, request);
    }
}
