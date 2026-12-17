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
import java.util.function.Consumer;

final class AdminTopicWordsAdapter extends ArrayAdapter<String> {
    private final Context context;
    private final LayoutInflater inflater;
    private final LearningCatalog catalog;
    private final Consumer<String> onEdit;
    private final Consumer<String> onDelete;

    AdminTopicWordsAdapter(Context context, LearningCatalog catalog, List<String> wordIds,
            Consumer<String> onEdit, Consumer<String> onDelete) {
        super(context, R.layout.item_catalog, wordIds);
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.catalog = catalog;
        this.onEdit = onEdit;
        this.onDelete = onDelete;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemCatalogBinding row = recycled == null
                ? ItemCatalogBinding.inflate(inflater, parent, false)
                : ItemCatalogBinding.bind(recycled);
        String id = getItem(position);
        Entry entry = catalog.words.get(id);
        row.icon.setImageResource(R.drawable.ic_nav_study);
        row.title.setText(WordContent.wordLabel(entry.word, entry.partOfSpeech));
        row.detail.setText(WordContent.summary(entry.meaning));
        row.edit.setContentDescription(context.getString(R.string.catalog_edit) + " " + entry.word);
        row.edit.setOnClickListener(view -> onEdit.accept(id));
        row.delete.setContentDescription(context.getString(R.string.catalog_delete) + " " + entry.word);
        row.delete.setOnClickListener(view -> onDelete.accept(id));
        return row.getRoot();
    }
}
