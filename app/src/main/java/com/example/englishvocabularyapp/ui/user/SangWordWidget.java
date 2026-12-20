package com.example.englishvocabularyapp.ui.user;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.WordContent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class SangWordWidget extends AppWidgetProvider {
    private static final String PREFS = "sang_widget";

    static ComponentName component(Context context) {
        return new ComponentName(context, SangWordWidget.class);
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        render(context, manager, ids);
    }

    @Override public void onDeleted(Context context, int[] ids) {
        SharedPreferences.Editor editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int id : ids) for (String field : new String[]{":id", ":day", ":word", ":ipa", ":meaning"}) {
            editor.remove(id + field);
        }
        editor.apply();
        super.onDeleted(context, ids);
    }

    private void render(Context context, AppWidgetManager manager, int[] ids) {
        if (ids.length == 0) return;
        LearningCatalog catalog = CatalogRepository.current();
        for (int id : ids) renderContent(context, manager, id, catalog);
        if (catalog != null) return;

        PendingResult pending = goAsync();
        Handler main = new Handler(Looper.getMainLooper());
        AtomicBoolean finished = new AtomicBoolean();
        Runnable timeout = () -> { if (finished.compareAndSet(false, true)) pending.finish(); };
        main.postDelayed(timeout, 8000);
        new CatalogRepository(context).load(false).addOnCompleteListener(task -> {
            if (!finished.compareAndSet(false, true)) return;
            main.removeCallbacks(timeout);
            try {
                if (task.isSuccessful()) {
                    for (int id : ids) renderContent(context, manager, id, task.getResult().catalog);
                }
            } finally {
                pending.finish();
            }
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

    private void renderContent(Context context, AppWidgetManager manager, int id, LearningCatalog catalog) {
        RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget_sang_word);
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
        view.setTextViewText(R.id.widgetWord, prefs.getString(id + ":word", context.getString(R.string.sang_widget_no_words)));
        String ipa = prefs.getString(id + ":ipa", "");
        String meaning = prefs.getString(id + ":meaning", "");
        view.setTextViewText(R.id.widgetIpa, ipa);
        view.setViewVisibility(R.id.widgetIpa, ipa.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        view.setTextViewText(R.id.widgetMeaning, meaning);
        view.setViewVisibility(R.id.widgetMeaning, meaning.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        Intent openDaily = DailyVocabularyActivity.intent(context)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openDailyIntent = PendingIntent.getActivity(context, 83, openDaily,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        view.setOnClickPendingIntent(R.id.widgetWordCard, openDailyIntent);
        view.setOnClickPendingIntent(R.id.widgetOpenDaily, openDailyIntent);
        manager.updateAppWidget(id, view);
    }
}
