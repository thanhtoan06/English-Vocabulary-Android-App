package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.ui.components.ExamCelebration;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

final class StreakManager {
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private static final long SHOW_DURATION_MS = 3500L;

    static final class Result {
        final int currentStreak;
        final int longestStreak;
        final boolean todayCompleted;
        final boolean todayFlagAlreadySaved;
        final Set<String> completedDates;

        Result(int currentStreak, int longestStreak, boolean todayCompleted,
                boolean todayFlagAlreadySaved, Set<String> completedDates) {
            this.currentStreak = currentStreak;
            this.longestStreak = longestStreak;
            this.todayCompleted = todayCompleted;
            this.todayFlagAlreadySaved = todayFlagAlreadySaved;
            this.completedDates = Collections.unmodifiableSet(completedDates);
        }
    }

    private StreakManager() {}

    static Result calculate(Map<String, Double> dailyMinutes, Set<String> metDates, int goal, long now) {
        Set<String> completed = new HashSet<>();
        if (metDates != null) {
            for (String date : metDates) {
                if (isValidDate(date)) completed.add(date);
            }
        }
        String todayKey = StudyClock.date(now);
        if (dailyMinutes != null) {
            for (Map.Entry<String, Double> entry : dailyMinutes.entrySet()) {
                Double minutes = entry.getValue();
                if (todayKey.equals(entry.getKey()) && minutes != null && minutes >= goal) {
                    completed.add(entry.getKey());
                }
            }
        }

        completed.removeIf(date -> date.compareTo(todayKey) > 0);
        List<String> sortedDays = new ArrayList<>(completed);
        Collections.sort(sortedDays);

        int longest = 0;
        int chain = 0;
        long previousMillis = Long.MIN_VALUE;
        for (String day : sortedDays) {
            long dayNumber = StudyClock.dayOf(parseDate(day));
            if (previousMillis != Long.MIN_VALUE && dayNumber == previousMillis + 1) {
                chain++;
            } else {
                chain = 1;
            }
            previousMillis = dayNumber;
            if (chain > longest) longest = chain;
        }

        boolean todayCompleted = completed.contains(todayKey);
        boolean todayFlagSaved = metDates != null && metDates.contains(todayKey);

        int current = 0;
        Calendar cursor = Calendar.getInstance(ZONE);
        cursor.setTimeInMillis(now);
        if (!todayCompleted) cursor.add(Calendar.DAY_OF_MONTH, -1);
        while (completed.contains(StudyClock.date(cursor.getTimeInMillis()))) {
            current++;
            cursor.add(Calendar.DAY_OF_MONTH, -1);
        }
        return new Result(current, longest, todayCompleted, todayFlagSaved, completed);
    }

    private static boolean isValidDate(String date) {
        return parseDate(date) != Long.MIN_VALUE;
    }

    private static long parseDate(String date) {
        if (date == null || date.length() != 10) return Long.MIN_VALUE;
        SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        parser.setLenient(false);
        parser.setTimeZone(ZONE);
        ParsePosition position = new ParsePosition(0);
        java.util.Date parsed = parser.parse(date, position);
        if (parsed == null || position.getIndex() != date.length()
                || !date.equals(parser.format(parsed))) return Long.MIN_VALUE;
        return parsed.getTime();
    }

    static void syncAndCheckCelebration(Activity activity) {
        syncAndCheckCelebration(activity, null);
    }

    static void syncAndCheckCelebration(Activity activity, Runnable onInboxChanged) {
        FirebaseManager firebase = FirebaseManager.getInstance();
        String uid = firebase.getCurrentUid();
        if (uid == null || activity.isFinishing() || activity.isDestroyed()) return;

        FirebaseFirestore db = firebase.getFirestore();
        db.collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(activity, profile -> {
                    if (profile == null || !profile.exists() || !uid.equals(firebase.getCurrentUid())) return;
                    Long goalValue = profile.getLong("dailyGoalMinutes");
                    int goal = (goalValue != null && goalValue > 0)
                            ? goalValue.intValue() : Constants.DEFAULT_DAILY_GOAL_MINUTES;
                    long storedCurrent = profile.getLong("currentStreak") != null
                            ? profile.getLong("currentStreak") : 0L;
                    long storedLongest = profile.getLong("longestStreak") != null
                            ? profile.getLong("longestStreak") : 0L;

                    db.collection(Constants.COLLECTION_DAILY_STATS)
                            .whereEqualTo("uid", uid).get()
                            .addOnSuccessListener(activity, snapshot -> {
                                if (!uid.equals(firebase.getCurrentUid())
                                        || activity.isFinishing() || activity.isDestroyed()) return;

                                Map<String, Double> daily = new HashMap<>();
                                Set<String> metDates = new HashSet<>();
                                for (DocumentSnapshot row : snapshot) {
                                    String date = row.getString("date");
                                    if (date == null) continue;
                                    Double minutes = row.getDouble("minutesLearned");
                                    if (minutes != null) daily.put(date, minutes);
                                    if (Boolean.TRUE.equals(row.getBoolean("goalMet"))) {
                                        metDates.add(date);
                                    }
                                }

                                long now = Calendar.getInstance(ZONE).getTimeInMillis();
                                String todayKey = StudyClock.date(now);
                                Result result = calculate(daily, metDates, goal, now);
                                WordOfDayWidget.saveStats(activity, uid, todayKey,
                                        daily.getOrDefault(todayKey, 0.0), goal,
                                        result.currentStreak, result.todayCompleted);

                                if (result.todayCompleted && !result.todayFlagAlreadySaved) {
                                    Map<String, Object> flag = new HashMap<>();
                                    flag.put("goalMet", true);
                                    db.collection(Constants.COLLECTION_DAILY_STATS)
                                            .document(uid + "_" + todayKey)
                                            .set(flag, SetOptions.merge());
                                }

                                if (storedCurrent != result.currentStreak || storedLongest != result.longestStreak) {
                                    Map<String, Object> updates = new HashMap<>();
                                    updates.put("currentStreak", result.currentStreak);
                                    updates.put("longestStreak", result.longestStreak);
                                    db.collection(Constants.COLLECTION_USERS)
                                            .document(uid)
                                            .set(updates, SetOptions.merge());
                                }

                                if (result.todayCompleted && shouldCelebrateToday(activity, todayKey)) {
                                    if (NotificationInbox.addGoalCompleted(activity, uid,
                                            Math.max(1, result.currentStreak))) {
                                        markCelebratedToday(activity, todayKey);
                                        if (onInboxChanged != null) onInboxChanged.run();
                                        showCelebrationBanner(activity, Math.max(1, result.currentStreak));
                                    }
                                }
                            });
                });
    }

    private static boolean shouldCelebrateToday(Context context, String todayKey) {
        LearningData data = LearningData.get(context);
        if (data == null || !data.isSynced(LearningData.PREFERENCES)) return false;
        String prefKey = LearningData.key(LearningData.PREFERENCES, "streak_celebration");
        Map<String, Object> row = data.get(prefKey);
        return row == null || !todayKey.equals(row.get("lastDate"));
    }

    private static void markCelebratedToday(Context context, String todayKey) {
        LearningData data = LearningData.get(context);
        if (data != null) {
            data.put(LearningData.key(LearningData.PREFERENCES, "streak_celebration"),
                    LearningData.fields("lastDate", todayKey));
        }
    }

    private static void showCelebrationBanner(Activity activity, int streakDays) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        if (content.findViewById(R.id.goalCelebrationOverlay) != null) return;

        View banner = LayoutInflater.from(activity)
                .inflate(R.layout.view_goal_celebration, content, false);
        TextView streakText = banner.findViewById(R.id.tvCelebrationStreak);
        streakText.setText("Chuỗi " + streakDays + " ngày liên tiếp");

        WindowInsetsCompat rootInsets = ViewCompat.getRootWindowInsets(content);
        int topInset = rootInsets != null
                ? rootInsets.getInsets(WindowInsetsCompat.Type.statusBars()
                | WindowInsetsCompat.Type.displayCutout()).top
                : 0;
        int extraTop = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        banner.setPadding(banner.getPaddingLeft(), topInset + extraTop,
                banner.getPaddingRight(), banner.getPaddingBottom());

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
        );
        content.addView(banner, params);
        ExamCelebration.play(content);

        View icon = banner.findViewById(R.id.ivCelebrationIcon);
        banner.setAlpha(0f);
        banner.setTranslationY(-140f);
        banner.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(420)
                .setInterpolator(new OvershootInterpolator(1.05f))
                .start();

        if (icon != null) {
            icon.setScaleX(0.4f);
            icon.setScaleY(0.4f);
            icon.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setStartDelay(120)
                    .setDuration(420)
                    .setInterpolator(new OvershootInterpolator(1.6f))
                    .start();
        }

        Handler handler = new Handler(Looper.getMainLooper());
        Runnable dismiss = new Runnable() {
            boolean done;

            @Override
            public void run() {
                if (done) return;
                done = true;
                banner.animate()
                        .alpha(0f)
                        .translationY(-140f)
                        .setDuration(280)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> {
                            if (banner.getParent() == content) content.removeView(banner);
                        })
                        .start();
            }
        };
        banner.setOnClickListener(v -> {
            handler.removeCallbacks(dismiss);
            dismiss.run();
        });
        handler.postDelayed(dismiss, SHOW_DURATION_MS);
    }
}
