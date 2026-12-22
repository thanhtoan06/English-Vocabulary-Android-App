package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Source;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class DailyGoalReminderWorker extends Worker {
    private static final long TASK_TIMEOUT_SECONDS = 45;

    public DailyGoalReminderWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        String uid = getInputData().getString("uid");
        String date = getInputData().getString("date");
        FirebaseManager firebase = FirebaseManager.getInstance();
        if (uid == null || date == null || !uid.equals(firebase.getCurrentUid())
                || !date.equals(StudyClock.date(System.currentTimeMillis()))) {
            return Result.success();
        }

        Context context = getApplicationContext();
        SharedPreferences settings = StudyReminderReceiver.settings(context);
        if (!isReminderEnabled(settings, uid) || !StudyReminderReceiver.canDeliver(context)) {
            return Result.success();
        }

        try {
            DocumentSnapshot profile = Tasks.await(firebase.getUsersRef().document(uid)
                    .get(Source.SERVER), TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            DocumentSnapshot daily = Tasks.await(firebase.getFirestore()
                    .collection(Constants.COLLECTION_DAILY_STATS)
                    .document(uid + "_" + date).get(Source.SERVER),
                    TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!uid.equals(firebase.getCurrentUid())
                    || !date.equals(StudyClock.date(System.currentTimeMillis()))
                    || !isReminderEnabled(settings, uid)) {
                return Result.success();
            }

            Long configuredGoal = profile.exists() ? profile.getLong("dailyGoalMinutes") : null;
            int goal = configuredGoal != null
                    && (configuredGoal == 5 || configuredGoal == 15 || configuredGoal == 30)
                    ? configuredGoal.intValue() : Constants.DEFAULT_DAILY_GOAL_MINUTES;
            Object storedMinutes = daily.exists() ? daily.get("minutesLearned") : null;
            long studiedMillis = 0;
            if (storedMinutes instanceof Number) {
                double minutes = ((Number) storedMinutes).doubleValue();
                if (Double.isFinite(minutes) && minutes > 0) {
                    studiedMillis = Math.round(minutes * 60000);
                }
            }
            boolean alreadyCompleted = Boolean.TRUE.equals(daily.getBoolean("goalMet"))
                    || studiedMillis >= goal * 60000L;
            if (!alreadyCompleted && StudyReminderReceiver.canDeliver(context)) {
                StudyReminderReceiver.notifyReminder(context);
            }
            return Result.success();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            Log.w("DailyGoalReminder", "Reminder check was interrupted", error);
            return Result.retry();
        } catch (ExecutionException | TimeoutException error) {
            Log.e("DailyGoalReminder", "Could not check today's goal before reminding", error);
            return Result.retry();
        }
    }

    private boolean isReminderEnabled(SharedPreferences settings, String uid) {
        return uid.equals(settings.getString("uid", null))
                && settings.getBoolean("enabled", false);
    }
}
