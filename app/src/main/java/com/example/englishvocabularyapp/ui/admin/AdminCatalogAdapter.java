package com.example.englishvocabularyapp.ui.admin;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.LearningCatalog.Entry;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ItemCatalogBinding;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class AdminCatalogAdapter extends ArrayAdapter<String> {
    private final Context context;
    private final LayoutInflater inflater;
    private final LearningCatalog catalog;
    private final Map<String, Integer> topicWordCounts;
    private final boolean words;
    private final Consumer<String> onEdit;
    private final Consumer<String> onDelete;

    AdminCatalogAdapter(Context context, LearningCatalog catalog, Map<String, Integer> topicWordCounts,
            List<String> ids, boolean words, Consumer<String> onEdit, Consumer<String> onDelete) {
        super(context, R.layout.item_catalog, ids);
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.catalog = catalog;
        this.topicWordCounts = topicWordCounts;
        this.words = words;
        this.onEdit = onEdit;
        this.onDelete = onDelete;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemCatalogBinding row = recycled == null
                ? ItemCatalogBinding.inflate(inflater, parent, false)
                : ItemCatalogBinding.bind(recycled);
        String id = getItem(position);
        if (words) {
            Entry item = catalog.words.get(id);
            row.icon.setImageResource(R.drawable.ic_nav_study);
            row.title.setText(WordContent.wordLabel(item.word, item.partOfSpeech));
            row.detail.setText(context.getString(R.string.catalog_word_topic,
                    catalog.topics.get(item.topicId)) + "\n" + WordContent.summary(item.meaning));
        } else {
            row.icon.setImageResource(R.drawable.ic_folder);
            row.title.setText(catalog.topics.get(id));
            row.detail.setText(context.getString(R.string.catalog_word_count,
                    topicWordCounts.getOrDefault(id, 0)));
        }
        row.edit.setContentDescription(context.getString(R.string.catalog_edit) + " " + row.title.getText());
        row.edit.setOnClickListener(view -> onEdit.accept(id));
        row.delete.setContentDescription(context.getString(R.string.catalog_delete) + " "
                + row.title.getText());
        row.delete.setOnClickListener(view -> onDelete.accept(id));
        return row.getRoot();
    }
}
