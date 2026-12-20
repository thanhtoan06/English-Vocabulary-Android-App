package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class NotificationSyncWorker extends Worker {
    private static final long TASK_TIMEOUT_SECONDS = 45;
    private static final List<String> REQUIRED_GROUPS = Arrays.asList(
            LearningData.NOTIFICATIONS,
            LearningData.PREFERENCES,
            LearningData.PROGRESS,
            LearningData.SESSIONS,
            LearningData.WORDS
    );

    public NotificationSyncWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        FirebaseManager firebase = FirebaseManager.getInstance();
        String uid = firebase.getCurrentUid();
        if (uid == null) return Result.success();

        try {
            Tasks.await(new CatalogRepository(getApplicationContext()).load(false),
                    TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!uid.equals(firebase.getCurrentUid())) return Result.success();

            LearningData data = LearningData.open(getApplicationContext());
            if (!data.awaitSynced(REQUIRED_GROUPS, TimeUnit.SECONDS.toMillis(TASK_TIMEOUT_SECONDS))) {
                return Result.retry();
            }
            if (!uid.equals(firebase.getCurrentUid())) return Result.success();

            VocabularyStore store = new VocabularyStore(getApplicationContext());
            NotificationInbox.trackCatalog(getApplicationContext(), uid);
            NotificationInbox.syncDaily(getApplicationContext(), uid, store);
            syncGoalCompletion(firebase, uid);
            return Result.success();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            Log.w("NotificationSync", "Background notification sync was interrupted", error);
            return Result.retry();
        } catch (ExecutionException | TimeoutException error) {
            if (!uid.equals(firebase.getCurrentUid())) return Result.success();
            Log.e("NotificationSync", "Could not sync notifications in the background", error);
            return Result.retry();
        }
    }

    private void syncGoalCompletion(FirebaseManager firebase, String uid)
            throws ExecutionException, InterruptedException, TimeoutException {
        DocumentSnapshot profile = Tasks.await(
                firebase.getUsersRef().document(uid).get(),
                TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        QuerySnapshot stats = Tasks.await(
                firebase.getFirestore().collection(Constants.COLLECTION_DAILY_STATS)
                        .whereEqualTo("uid", uid).get(),
                TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (!uid.equals(firebase.getCurrentUid())) return;

        Long goalValue = profile.exists() ? profile.getLong("dailyGoalMinutes") : null;
        int goal = goalValue != null && goalValue > 0
                ? goalValue.intValue() : Constants.DEFAULT_DAILY_GOAL_MINUTES;
        Map<String, Double> dailyMinutes = new HashMap<>();
        Set<String> metDates = new HashSet<>();
        for (DocumentSnapshot row : stats) {
            String date = row.getString("date");
            if (date == null) continue;
            Object minutes = row.get("minutesLearned");
            if (minutes instanceof Number) {
                dailyMinutes.put(date, ((Number) minutes).doubleValue());
            }
            if (Boolean.TRUE.equals(row.getBoolean("goalMet"))) metDates.add(date);
        }

        long now = System.currentTimeMillis();
        StreakManager.Result result = StreakManager.calculate(dailyMinutes, metDates, goal, now);
        if (!result.todayCompleted) return;

        String today = StudyClock.date(now);
        if (!result.todayFlagAlreadySaved) {
            Map<String, Object> flag = new HashMap<>();
            flag.put("uid", uid);
            flag.put("date", today);
            flag.put("goalMet", true);
            Tasks.await(firebase.getFirestore().collection(Constants.COLLECTION_DAILY_STATS)
                    .document(uid + "_" + today).set(flag, SetOptions.merge()),
                    TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        }
        NotificationInbox.addGoalCompleted(
                getApplicationContext(), uid, Math.max(1, result.currentStreak));
    }
}
