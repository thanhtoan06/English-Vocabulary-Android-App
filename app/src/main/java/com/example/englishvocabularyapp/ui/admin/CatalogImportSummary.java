package com.example.englishvocabularyapp.ui.admin;

import android.content.Context;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import java.util.Map;

final class CatalogImportSummary {
    private CatalogImportSummary() {}

    static CharSequence describe(Context context, LearningCatalog current, LearningCatalog next) {
        int words = next.words.size() - current.words.size();
        int topics = next.topics.size() - current.topics.size();
        Map<String, Integer> added = new java.util.LinkedHashMap<>();
        next.words.forEach((id, item) -> {
            if (!current.words.containsKey(id)) {
                added.merge(item.topicId, 1, Integer::sum);
            }
        });
        StringBuilder summary = new StringBuilder(context.getString(
                R.string.admin_catalog_import_summary, words, added.size(), topics));
        added.forEach((id, count) -> summary.append("\n\n").append(context.getString(
                R.string.admin_catalog_import_summary_topic, next.topics.get(id), count)));
        return summary;
    }
}
