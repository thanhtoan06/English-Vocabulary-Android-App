package com.example.englishvocabularyapp.ui.user;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RemoteViews;
import android.widget.TextView;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class WordOfDayWidget extends AppWidgetProvider {
    static final String PREFS = "sang_widget";
    private static final String KEY_STATS_UID = "stats_uid";
    private static final String KEY_STATS_DAY = "stats_day";
    private static final String KEY_STATS_MINUTES = "stats_minutes";
    private static final String KEY_STATS_GOAL = "stats_goal";
    private static final String KEY_STATS_STREAK = "stats_streak";

    private static final String KEY_KEPT = "stats_kept";
    static final int SIZE_COMPACT = 0;
    static final int SIZE_MEDIUM = 1;
    static final int SIZE_LARGE = 2;

    private static final String KEY_PALETTE = "widget_palette";

    enum Palette {
        PAPER(R.id.themePaper, R.drawable.bg_word_widget_card, R.drawable.bg_widget_stats,
                0xFF171C3A, 0xFF3453C6, 0xFF49536D),
        MINT(R.id.themeMint, R.drawable.bg_word_widget_mint, R.drawable.bg_widget_stats,
                0xFF0B3734, 0xFF006852, 0xFF345D55),
        NIGHT(R.id.themeNight, R.drawable.bg_word_widget_night, R.drawable.bg_widget_stats_night,
                0xFFFFFFFF, 0xFFC7BAFF, 0xFFDEE3FF);

        final int option, card, panel, ink, accent, secondary;

        Palette(int option, int card, int panel, int ink, int accent, int secondary) {
            this.option = option;
            this.card = card;
            this.panel = panel;
            this.ink = ink;
            this.accent = accent;
            this.secondary = secondary;
        }
    }

    static Palette palette(Context context) {
        String saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_PALETTE, Palette.PAPER.name());
        for (Palette palette : Palette.values()) {
            if (palette.name().equals(saved)) return palette;
        }
        return Palette.PAPER;
    }

    static void selectPalette(Context context, int option) {
        for (Palette palette : Palette.values()) {
            if (palette.option != option) continue;
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_PALETTE, palette.name()).apply();
            refresh(context);
            return;
        }
    }

    static ComponentName component(Context context) {
        return new ComponentName(context, SangWordWidget.class);
    }

    static void saveStats(Context context, String uid, String day, double minutes,
            int goal, int streak, boolean kept) {
        if (context == null || uid == null || day == null) return;
        SharedPreferences.Editor editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        editor.putString(KEY_STATS_UID, uid);
        editor.putString(KEY_STATS_DAY, day);
        editor.putFloat(KEY_STATS_MINUTES, (float) Math.max(0.0, minutes));
        editor.putInt(KEY_STATS_GOAL, goal > 0 ? goal : Constants.DEFAULT_DAILY_GOAL_MINUTES);
        editor.putInt(KEY_STATS_STREAK, Math.max(0, streak));
        editor.putBoolean(KEY_KEPT, kept);
        editor.apply();
        refresh(context);
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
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

    static boolean keptToday(Context context, String uid) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return uid != null && uid.equals(prefs.getString(KEY_STATS_UID, null))
                && StudyClock.date(System.currentTimeMillis()).equals(prefs.getString(KEY_STATS_DAY, null))
                && (prefs.getBoolean(KEY_KEPT, false) || cachedMinutes(context, uid) >= cachedGoal(context, uid));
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
        Runnable timeout = () -> {
            if (finished.compareAndSet(false, true)) pending.finish();
        };
        Runnable done = () -> {
            if (remaining.decrementAndGet() <= 0 && finished.compareAndSet(false, true)) {
                main.removeCallbacks(timeout);
                pending.finish();
            }
        };
        main.postDelayed(timeout, 8000);

        if (needCatalog) {
            new CatalogRepository(context).load(false).addOnCompleteListener(task -> {
                try {
                    if (task.isSuccessful() && !finished.get()) {
                        for (int id : ids) renderContent(context, manager, id, task.getResult().catalog);
                    }
                } finally {
                    done.run();
                }
            });
        }

        if (needStats) {
            fetchStatsAndRender(context, uid, done);
        }
    }

    private void fetchStatsAndRender(Context context, String uid, Runnable done) {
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
                                    if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())
                                            || !today.equals(StudyClock.date(System.currentTimeMillis()))) return;
                                    if (!dailyTask.isSuccessful() || dailyTask.getResult() == null) return;
                                    DocumentSnapshot daily = dailyTask.getResult();
                                    Object value = daily.get("minutesLearned");
                                    double minutes = value instanceof Number ? ((Number) value).doubleValue() : 0;
                                    if (!Double.isFinite(minutes) || minutes < 0) minutes = 0;
                                    boolean kept = Boolean.TRUE.equals(daily.get("goalMet")) || minutes >= finalGoal;
                                    saveStats(context, uid, today, minutes, finalGoal, finalStreak, kept);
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

    private static void renderContent(Context context, AppWidgetManager manager, int id,
            LearningCatalog catalog) {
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
                        .putString(id + ":meaning", WordContent.summary(word.meaning)).apply();
            }
        }

        String wordText = prefs.getString(id + ":word", context.getString(R.string.word_widget_no_words));
        String ipa = prefs.getString(id + ":ipa", "");
        String meaning = prefs.getString(id + ":meaning", "");
        Bundle options = manager.getAppWidgetOptions(id);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            List<SizeF> sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            if (sizes != null && !sizes.isEmpty() && sizes.size() <= 16) {
                Map<SizeF, RemoteViews> layouts = new LinkedHashMap<>();
                for (SizeF size : sizes) {
                    if (size == null || size.getWidth() <= 0 || size.getHeight() <= 0) continue;
                    layouts.put(size, buildViews(context, Math.round(size.getWidth()),
                            Math.round(size.getHeight()), wordText, ipa, meaning));
                }
                if (!layouts.isEmpty()) {
                    manager.updateAppWidget(id, new RemoteViews(layouts));
                    return;
                }
            }
        }

        // Older launchers report the narrowest width in portrait and shortest height in landscape.
        int width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300);
        int height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160);
        int portraitHeight = Math.max(height, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT));
        int landscapeWidth = Math.max(width, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH));
        RemoteViews portrait = buildViews(context, width, portraitHeight, wordText, ipa, meaning);
        RemoteViews landscape = buildViews(context, landscapeWidth, height, wordText, ipa, meaning);
        manager.updateAppWidget(id, new RemoteViews(landscape, portrait));
    }

    private static RemoteViews buildViews(Context context, int width, int height,
            String word, String ipa, String meaning) {
        return bindWidget(context, null, width, height, word, ipa, meaning).remote;
    }

    static View buildPreview(ViewGroup parent, int width, int height,
            String word, String ipa, String meaning) {
        return bindWidget(parent.getContext(), parent, width, height, word, ipa, meaning).preview;
    }

    private static WidgetViews bindWidget(Context context, ViewGroup previewParent, int width,
            int height, String word, String ipa, String meaning) {
        int tier = width < 220 ? SIZE_COMPACT : height < 100 ? SIZE_MEDIUM : SIZE_LARGE;
        int layout = tier == SIZE_LARGE ? R.layout.widget_word_of_day_large
                : tier == SIZE_MEDIUM ? R.layout.widget_word_of_day_medium : R.layout.widget_word_of_day;
        WidgetViews view = new WidgetViews(context, layout, previewParent);
        Palette palette = palette(context);
        view.background(R.id.widgetWordCard, palette.card);
        bindWord(context, view, tier, width, height, word, ipa, meaning);

        Intent openDaily = DailyVocabularyActivity.intent(context);
        view.openOnClick(R.id.widgetWordCard, 83, openDaily);

        if (tier == SIZE_COMPACT) return view;
        String uid = FirebaseManager.getInstance().getCurrentUid();
        boolean kept = keptToday(context, uid);
        int streak = Math.max(kept ? 1 : 0, cachedStreak(context, uid));
        boolean large = tier == SIZE_LARGE;
        boolean narrow = width < 280;
        boolean full = large && height >= 165;
        boolean showFlame = large ? width >= 265 : height >= 74;
        int panel = large ? R.id.widgetStatsPanel : R.id.widgetStreakBadge;
        view.background(panel, palette.panel);
        view.show(R.id.widgetFlame, showFlame);
        view.image(R.id.widgetFlame, kept
                ? R.drawable.ic_widget_kept : R.drawable.ic_widget_flame);

        int reminder = large && width >= 330 ? R.string.widget_keep_full : R.string.widget_keep;
        String status = context.getString(kept ? R.string.widget_kept
                : streak > 0 ? reminder : R.string.widget_start);
        String detail = streak == 0 ? context.getString(R.string.widget_begin)
                : context.getString(large && !narrow ? R.string.widget_run : R.string.widget_streak_days, streak);
        int statusWidth = large ? Math.round((width - 20) * 0.54f) - (showFlame ? 47 : 21)
                : narrow ? 72 : 91;
        float statusSize = large && !narrow ? 14 : narrow ? 11 : 12;
        float detailSize = large && !narrow ? 12 : 10.5f;
        view.text(R.id.widgetStreak, status, fit(status, statusWidth, statusSize,
                Typeface.DEFAULT_BOLD), kept ? palette.accent : palette.ink);
        view.text(R.id.widgetStreakDetail, detail,
                fit(detail, statusWidth, detailSize, Typeface.DEFAULT), palette.secondary);
        view.description(R.id.widgetStreakBadge, status + ", " + detail);

        if (kept) {
            view.openOnClick(R.id.widgetStreakBadge, 84, new Intent(context, StreakActivity.class));
        } else {
            view.openOnClick(R.id.widgetStreakBadge, 83, openDaily);
        }

        if (large) {
            int goal = cachedGoal(context, uid);
            double minutes = cachedMinutes(context, uid);
            int progress = (int) Math.min(100, minutes * 100.0 / goal);
            String goalLabel = context.getString(minutes >= goal ? R.string.widget_goal_done : R.string.widget_goal);
            String time = context.getString(R.string.widget_minutes, (int) minutes, goal);
            int available = Math.round((width - 20) * 0.46f) - 24;
            int edge = height >= 185 ? 11 : height >= 135 ? 8 : 5;
            view.padding(R.id.widgetProgressPanel, 11, edge, 12, edge);
            view.show(R.id.widgetGoalLabel, full);
            view.text(R.id.widgetGoalLabel, goalLabel,
                    fit(goalLabel, available, 11.5f, Typeface.DEFAULT), palette.secondary);
            view.text(R.id.widgetProgressText, time,
                    fit(time, available, full ? 15 : 12, Typeface.DEFAULT_BOLD), palette.ink);
            view.progress(R.id.widgetProgressBar, progress);
            view.description(R.id.widgetProgressPanel, goalLabel + ", " + time);
            view.openOnClick(R.id.widgetProgressPanel, 85, new Intent(context, LearningProgressActivity.class));
        }
        return view;
    }

    private static void bindWord(Context context, WidgetViews view, int tier, int width,
            int height, String word, String ipa, String meaning) {
        boolean large = tier == SIZE_LARGE;
        boolean small = tier == SIZE_COMPACT;
        String pronunciation = ipa.trim();
        if (!pronunciation.isEmpty() && !pronunciation.startsWith("/")
                && !pronunciation.startsWith("[")) {
            pronunciation = "/" + pronunciation + "/";
        }

        // Leave the text the full width if the scene would squeeze the title or a long word.
        int boxWidth = large ? width - 30 : small ? width - 19 : width - (width < 280 ? 120 : 137);
        int boxHeight = !large ? height : height - (height >= 185 ? 80
                : height >= 165 ? 73 : height >= 135 ? 54 : 47);
        if (large) view.padding(R.id.widgetVocabulary, 10, 0, 0, 0);
        int column = Math.round(boxWidth * 0.63f) - 2;
        Typeface heavy = Typeface.create("sans-serif-black", Typeface.NORMAL);
        boolean showArt = column >= 74 && fit(word, column, 20, heavy) >= (small ? 15 : 17);
        if (!showArt) column = boxWidth - 4;
        view.show(R.id.widgetFlight, showArt);

        String title = context.getString(R.string.widget_daily_title);
        boolean shortRow = boxHeight < 77;
        float scale = Math.min(1.12f, context.getResources().getConfiguration().fontScale);
        float titleSize = fit(title, column, (shortRow ? 11 : large ? 14 : small ? 11 : 12) * scale,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        float ipaSize = shortRow ? 10.5f : large ? 15 : 12;
        float meaningSize = shortRow ? 12 : large ? 18 : 14;
        float wordSize = fit(word, column, (large ? 42 : small ? 23 : 26) * scale, heavy);
        boolean inline = (shortRow || tier == SIZE_MEDIUM) && !pronunciation.isEmpty();
        if (inline) {
            Paint ipaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            ipaPaint.setTextSize(ipaSize);
            int remaining = column - Math.round(ipaPaint.measureText(pronunciation)) - 8;
            float inlineSize = fit(word, remaining, wordSize, heavy);
            if (inlineSize >= 19 || boxHeight < 68) wordSize = Math.max(15, inlineSize);
            else inline = false;
        }
        float inset = Math.min(18, Math.max(4, (boxHeight - 52) * 0.30f));
        float available = (boxHeight - inset) / 1.20f - titleSize - meaningSize;
        if (!inline && !pronunciation.isEmpty()) available -= ipaSize;
        wordSize = Math.max(14, Math.min(available, wordSize));
        view.text(R.id.widgetDailyLabel, title, titleSize, 0xFFFFE89B);
        view.text(R.id.widgetWord, word, wordSize, 0xFFFFFFFF);
        view.text(R.id.widgetMeaning, meaning, meaningSize, 0xFFFFFFFF);
        view.show(R.id.widgetMeaning, !meaning.isEmpty());
        view.show(R.id.widgetIpa, inline);
        view.show(R.id.widgetIpaBelow, !inline && !pronunciation.isEmpty());
        view.text(inline ? R.id.widgetIpa : R.id.widgetIpaBelow, pronunciation, ipaSize, 0xFFDCEBFF);
    }

    private static float fit(String text, int width, float size, Typeface typeface) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(typeface);
        paint.setTextSize(100);
        float measured = paint.measureText(text);
        return measured == 0 ? size : Math.max(9, Math.min(size, width * 100f / measured));
    }

    // Bind the same content to ordinary views in Settings and RemoteViews on the launcher.
    private static final class WidgetViews {
        private final Context context;
        private final View preview;
        private final RemoteViews remote;

        WidgetViews(Context context, int layout, ViewGroup previewParent) {
            this.context = context;
            if (previewParent == null) {
                remote = new RemoteViews(context.getPackageName(), layout);
                preview = null;
            } else {
                remote = null;
                preview = LayoutInflater.from(context).inflate(layout, previewParent, false);
            }
        }

        void background(int id, int drawable) {
            if (remote != null) remote.setInt(id, "setBackgroundResource", drawable);
            else preview.findViewById(id).setBackgroundResource(drawable);
        }

        void show(int id, boolean visible) {
            int visibility = visible ? View.VISIBLE : View.GONE;
            if (remote != null) remote.setViewVisibility(id, visibility);
            else preview.findViewById(id).setVisibility(visibility);
        }

        void text(int id, String value, float size, int color) {
            if (remote != null) {
                remote.setTextViewText(id, value);
                remote.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size);
                remote.setTextColor(id, color);
            } else {
                TextView label = preview.findViewById(id);
                label.setText(value);
                label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
                label.setTextColor(color);
            }
        }

        void image(int id, int drawable) {
            if (remote != null) remote.setImageViewResource(id, drawable);
            else preview.<ImageView>findViewById(id).setImageResource(drawable);
        }

        void progress(int id, int percent) {
            if (remote != null) remote.setProgressBar(id, 100, percent, false);
            else preview.<ProgressBar>findViewById(id).setProgress(percent);
        }

        void description(int id, String value) {
            if (remote != null) remote.setContentDescription(id, value);
            else preview.findViewById(id).setContentDescription(value);
        }

        void padding(int id, int left, int top, int right, int bottom) {
            float density = context.getResources().getDisplayMetrics().density;
            int l = Math.round(left * density), t = Math.round(top * density);
            int r = Math.round(right * density), b = Math.round(bottom * density);
            if (remote != null) remote.setViewPadding(id, l, t, r, b);
            else preview.findViewById(id).setPadding(l, t, r, b);
        }

        void openOnClick(int id, int requestCode, Intent intent) {
            if (remote != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                remote.setOnClickPendingIntent(id, PendingIntent.getActivity(context, requestCode,
                        intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } else {
                preview.findViewById(id).setOnClickListener(v -> context.startActivity(intent));
            }
        }
    }
}
