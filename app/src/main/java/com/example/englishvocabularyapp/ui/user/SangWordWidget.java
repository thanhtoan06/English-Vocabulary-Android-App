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
import com.example.englishvocabularyapp.MainActivity;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.WordContent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

public class SangWordWidget extends AppWidgetProvider {
    private static final String REFRESH = "sang.widget.refresh";
    private static final String PREFS = "sang_widget";

    static ComponentName component(Context context) {
        return new ComponentName(context, SangWordWidget.class);
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        render(context, manager, ids, false);
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (REFRESH.equals(intent.getAction())) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            for (int installed : manager.getAppWidgetIds(component(context))) {
                if (installed == id) {
                    render(context, manager, new int[]{id}, true);
                    return;
                }
            }
            return;
        }
        super.onReceive(context, intent);
    }

    @Override public void onDeleted(Context context, int[] ids) {
        SharedPreferences.Editor editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int id : ids) for (String field : new String[]{":id", ":day", ":word", ":ipa", ":meaning"}) {
            editor.remove(id + field);
        }
        editor.apply();
        super.onDeleted(context, ids);
    }

    private void render(Context context, AppWidgetManager manager, int[] ids, boolean refresh) {
        if (ids.length == 0) return;
        LearningCatalog catalog = CatalogRepository.current();
        for (int id : ids) renderContent(context, manager, id, catalog, refresh);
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
                    for (int id : ids) renderContent(context, manager, id, task.getResult().catalog, refresh);
                }
            } finally {
                pending.finish();
            }
        });
    }

    static String previewWordId(Context context, LearningCatalog catalog, String previous, boolean refresh) {
        String day = StudyClock.date(System.currentTimeMillis());
        if (!refresh && catalog != null) {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            for (int id : manager.getAppWidgetIds(component(context))) {
                String current = prefs.getString(id + ":id", "");
                if (day.equals(prefs.getString(id + ":day", "")) && catalog.words.containsKey(current)) {
                    return current;
                }
            }
        }
        return pickWordId(catalog, day, previous, refresh);
    }

    private static String pickWordId(LearningCatalog catalog, String day, String previous, boolean refresh) {
        if (catalog == null || catalog.words.isEmpty()) return "";
        List<String> ids = new ArrayList<>(catalog.words.keySet());
        Collections.sort(ids);
        Random random = refresh ? new Random() : new Random(day.hashCode());
        int old = ids.indexOf(previous);
        if (old >= 0 && ids.size() > 1) {
            int next = random.nextInt(ids.size() - 1);
            return ids.get(next >= old ? next + 1 : next);
        }
        return ids.get(random.nextInt(ids.size()));
    }

    private void renderContent(Context context, AppWidgetManager manager, int id, LearningCatalog catalog, boolean refresh) {
        RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget_sang_word);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String day = StudyClock.date(System.currentTimeMillis());
        if (catalog != null && !catalog.words.isEmpty()) {
            String current = prefs.getString(id + ":id", "");
            if (refresh || !catalog.words.containsKey(current) || !day.equals(prefs.getString(id + ":day", ""))) {
                current = pickWordId(catalog, day, current, refresh);
            }
            LearningCatalog.Entry word = catalog.words.get(current);
            prefs.edit().putString(id + ":id", current).putString(id + ":day", day)
                    .putString(id + ":word", word.word).putString(id + ":ipa", word.ipa)
                    .putString(id + ":meaning", WordContent.meanings(word.meaning)).apply();
        }
        view.setTextViewText(R.id.widgetWord, prefs.getString(id + ":word", context.getString(R.string.sang_widget_no_words)));
        String ipa = prefs.getString(id + ":ipa", "");
        String meaning = prefs.getString(id + ":meaning", "");
        view.setTextViewText(R.id.widgetIpa, ipa);
        view.setViewVisibility(R.id.widgetIpa, ipa.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        view.setTextViewText(R.id.widgetMeaning, meaning);
        view.setViewVisibility(R.id.widgetMeaning, meaning.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        view.setOnClickPendingIntent(R.id.widgetWordCard, PendingIntent.getActivity(context, 83,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        view.setOnClickPendingIntent(R.id.widgetRefresh, PendingIntent.getBroadcast(context, id,
                new Intent(context, SangWordWidget.class).setAction(REFRESH)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        manager.updateAppWidget(id, view);
    }
}
