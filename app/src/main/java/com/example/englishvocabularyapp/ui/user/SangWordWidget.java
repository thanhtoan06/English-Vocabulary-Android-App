package com.example.englishvocabularyapp.ui.user;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.RemoteViews;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class SangWordWidget extends AppWidgetProvider {
    static final String PREFS = "sang_widget";
    private static final String KEY_STATS_UID = "stats_uid";
    private static final String KEY_STATS_DAY = "stats_day";
    private static final String KEY_STATS_MINUTES = "stats_minutes";
    private static final String KEY_STATS_GOAL = "stats_goal";
    private static final String KEY_STATS_STREAK = "stats_streak";

    static final int SIZE_COMPACT = 0;
    static final int SIZE_MEDIUM = 1;
    static final int SIZE_LARGE = 2;

    static ComponentName component(Context context) {
        return new ComponentName(context, SangWordWidget.class);
    }

    static void saveStats(Context context, String uid, String day, double minutes, int goal, int streak) {
        if (context == null || uid == null || day == null) return;
        SharedPreferences.Editor editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        editor.putString(KEY_STATS_UID, uid);
        editor.putString(KEY_STATS_DAY, day);
        editor.putFloat(KEY_STATS_MINUTES, (float) Math.max(0.0, minutes));
        editor.putInt(KEY_STATS_GOAL, goal > 0 ? goal : Constants.DEFAULT_DAILY_GOAL_MINUTES);
        editor.putInt(KEY_STATS_STREAK, Math.max(0, streak));
        editor.apply();
        refresh(context);
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(component(context));
        if (ids == null || ids.length == 0) return;
        LearningCatalog catalog = CatalogRepository.current();
        for (int id : ids) renderContent(context, manager, id, catalog);
    }

    static double cachedMinutes(Context context, String uid) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (uid == null || !uid.equals(prefs.getString(KEY_STATS_UID, null))) return 0.0;
        String today = StudyClock.date(System.currentTimeMillis());
        if (!today.equals(prefs.getString(KEY_STATS_DAY, null))) return 0.0;
        return Math.max(0.0, prefs.getFloat(KEY_STATS_MINUTES, 0f));
    }

    static int cachedGoal(Context context, String uid) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (uid == null || !uid.equals(prefs.getString(KEY_STATS_UID, null))) {
            return Constants.DEFAULT_DAILY_GOAL_MINUTES;
        }
        int goal = prefs.getInt(KEY_STATS_GOAL, Constants.DEFAULT_DAILY_GOAL_MINUTES);
        return goal > 0 ? goal : Constants.DEFAULT_DAILY_GOAL_MINUTES;
    }

    static int cachedStreak(Context context, String uid) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (uid == null || !uid.equals(prefs.getString(KEY_STATS_UID, null))) return 0;
        return Math.max(0, prefs.getInt(KEY_STATS_STREAK, 0));
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        render(context, manager, ids);
    }

    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
            int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions);
        renderContent(context, manager, appWidgetId, CatalogRepository.current());
    }

    @Override public void onDeleted(Context context, int[] ids) {
        SharedPreferences.Editor editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int id : ids) {
            for (String field : new String[]{":id", ":day", ":word", ":ipa", ":meaning"}) {
                editor.remove(id + field);
            }
        }
        editor.apply();
        super.onDeleted(context, ids);
    }

    private void render(Context context, AppWidgetManager manager, int[] ids) {
        if (ids.length == 0) return;
        LearningCatalog catalog = CatalogRepository.current();
        for (int id : ids) renderContent(context, manager, id, catalog);

        String uid = FirebaseManager.getInstance().getCurrentUid();
        boolean needCatalog = catalog == null;
        boolean needStats = uid != null;
        if (!needCatalog && !needStats) return;

        PendingResult pending = goAsync();
        Handler main = new Handler(Looper.getMainLooper());
        AtomicBoolean finished = new AtomicBoolean();
        AtomicInteger remaining = new AtomicInteger((needCatalog ? 1 : 0) + (needStats ? 1 : 0));
        Runnable done = () -> {
            if (remaining.decrementAndGet() <= 0 && finished.compareAndSet(false, true)) {
                pending.finish();
            }
        };
        Runnable timeout = () -> {
            if (finished.compareAndSet(false, true)) pending.finish();
        };
        main.postDelayed(timeout, 8000);

        if (needCatalog) {
            new CatalogRepository(context).load(false).addOnCompleteListener(task -> {
                try {
                    if (task.isSuccessful() && !finished.get()) {
                        for (int id : ids) renderContent(context, manager, id, task.getResult().catalog);
                    }
                } finally {
                    main.removeCallbacks(timeout);
                    done.run();
                }
            });
        }

        if (needStats) {
            fetchStatsAndRender(context, manager, ids, uid, done);
        }
    }

    private void fetchStatsAndRender(Context context, AppWidgetManager manager,
            int[] ids, String uid, Runnable done) {
        FirebaseFirestore db = FirebaseManager.getInstance().getFirestore();
        String today = StudyClock.date(System.currentTimeMillis());
        db.collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnCompleteListener(profileTask -> {
                    int goal = cachedGoal(context, uid);
                    int streak = cachedStreak(context, uid);
                    if (profileTask.isSuccessful() && profileTask.getResult() != null
                            && profileTask.getResult().exists()) {
                        DocumentSnapshot profile = profileTask.getResult();
                        Long g = profile.getLong("dailyGoalMinutes");
                        if (g != null && g > 0) goal = g.intValue();
                        Long s = profile.getLong("currentStreak");
                        if (s != null && s >= 0) streak = s.intValue();
                    }
                    final int finalGoal = goal;
                    final int finalStreak = streak;
                    db.collection(Constants.COLLECTION_DAILY_STATS)
                            .document(uid + "_" + today).get()
                            .addOnCompleteListener(dailyTask -> {
                                try {
                                    double minutes = cachedMinutes(context, uid);
                                    if (dailyTask.isSuccessful() && dailyTask.getResult() != null
                                            && dailyTask.getResult().exists()) {
                                        Double m = dailyTask.getResult().getDouble("minutesLearned");
                                        if (m != null && Double.isFinite(m) && m >= 0) minutes = m;
                                    }
                                    SharedPreferences.Editor editor = context
                                            .getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
                                    editor.putString(KEY_STATS_UID, uid);
                                    editor.putString(KEY_STATS_DAY, today);
                                    editor.putFloat(KEY_STATS_MINUTES, (float) minutes);
                                    editor.putInt(KEY_STATS_GOAL, finalGoal);
                                    editor.putInt(KEY_STATS_STREAK, finalStreak);
                                    editor.apply();
                                    LearningCatalog current = CatalogRepository.current();
                                    for (int id : ids) renderContent(context, manager, id, current);
                                } finally {
                                    done.run();
                                }
                            });
                });
    }

    static String dailyWordId(LearningCatalog catalog) {
        if (catalog == null || catalog.words.isEmpty()) return "";
        List<String> ids = new ArrayList<>(catalog.words.keySet());
        Collections.sort(ids);
        List<String> dailyIds = DailyVocabularySchedule.wordsForDay(
                ids, DailyVocabularySchedule.dayIndex(ids.size(), StudyClock.today()));
        return dailyIds.isEmpty() ? "" : dailyIds.get(0);
    }

    private static int sizeTier(AppWidgetManager manager, int id) {
        Bundle options = manager.getAppWidgetOptions(id);
        int minWidth = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) : 250;
        int minHeight = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110) : 110;
        if (minHeight >= 100) return SIZE_LARGE;
        if (minWidth >= 220) return SIZE_MEDIUM;
        return SIZE_COMPACT;
    }

    private static void renderContent(Context context, AppWidgetManager manager, int id,
            LearningCatalog catalog) {
        int tier = sizeTier(manager, id);
        int layoutId = tier == SIZE_LARGE ? R.layout.widget_sang_word_large
                : tier == SIZE_MEDIUM ? R.layout.widget_sang_word_medium
                : R.layout.widget_sang_word;

        RemoteViews view = new RemoteViews(context.getPackageName(), layoutId);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String day = StudyClock.date(System.currentTimeMillis());
        if (catalog != null) {
            String current = dailyWordId(catalog);
            LearningCatalog.Entry word = catalog.words.get(current);
            if (word == null) {
                prefs.edit().remove(id + ":id").remove(id + ":day")
                        .remove(id + ":word").remove(id + ":ipa").remove(id + ":meaning").apply();
            } else {
                prefs.edit().putString(id + ":id", current).putString(id + ":day", day)
                        .putString(id + ":word", word.word).putString(id + ":ipa", word.ipa)
                        .putString(id + ":meaning", WordContent.meanings(word.meaning)).apply();
            }
        }

        String wordText = prefs.getString(id + ":word", context.getString(R.string.sang_widget_no_words));
        String ipa = prefs.getString(id + ":ipa", "");
        String meaning = prefs.getString(id + ":meaning", "");
        view.setTextViewText(R.id.widgetWord, wordText);
        view.setTextViewText(R.id.widgetIpa, ipa);
        view.setViewVisibility(R.id.widgetIpa, ipa.isEmpty() ? View.GONE : View.VISIBLE);
        view.setTextViewText(R.id.widgetMeaning, meaning);
        view.setViewVisibility(R.id.widgetMeaning, meaning.isEmpty() ? View.GONE : View.VISIBLE);

        String uid = FirebaseManager.getInstance().getCurrentUid();
        int goal = cachedGoal(context, uid);
        double minutes = cachedMinutes(context, uid);
        int streak = cachedStreak(context, uid);
        int roundedMinutes = (int) Math.round(minutes);
        int progress = goal > 0 ? Math.min(100, (int) Math.round(minutes * 100.0 / goal)) : 0;

        Intent openDaily = DailyVocabularyActivity.intent(context)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openDailyIntent = PendingIntent.getActivity(context, 83, openDaily,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        view.setOnClickPendingIntent(R.id.widgetWordCard, openDailyIntent);
        view.setOnClickPendingIntent(R.id.widgetOpenDaily, openDailyIntent);

        Intent openStats = new Intent(context, SangProgressActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openStatsIntent = PendingIntent.getActivity(context, 84, openStats,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        if (tier == SIZE_MEDIUM) {
            view.setTextViewText(R.id.widgetStreak, String.valueOf(streak));
            view.setOnClickPendingIntent(R.id.widgetStreakBadge, openStatsIntent);
        } else if (tier == SIZE_LARGE) {
            view.setTextViewText(R.id.widgetStreak, streak + " ngày");
            String progressLabel = roundedMinutes >= goal && goal > 0
                    ? String.format(Locale.getDefault(), "%d/%d phút · Đạt!", roundedMinutes, goal)
                    : String.format(Locale.getDefault(), "%d / %d phút", roundedMinutes, goal);
            view.setTextViewText(R.id.widgetProgressText, progressLabel);
            view.setProgressBar(R.id.widgetProgressBar, 100, progress, false);
            view.setOnClickPendingIntent(R.id.widgetStreakBadge, openStatsIntent);
            view.setOnClickPendingIntent(R.id.widgetProgressPanel, openStatsIntent);
        }

        manager.updateAppWidget(id, view);
    }
}
