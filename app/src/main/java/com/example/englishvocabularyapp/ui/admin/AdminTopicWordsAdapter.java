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
import com.example.englishvocabularyapp.databinding.ItemAdminWordBinding;
import com.example.englishvocabularyapp.utils.WordSpeaker;

import java.util.List;
import java.util.function.Consumer;

final class AdminTopicWordsAdapter extends ArrayAdapter<String> {
    private final Context context;
    private final LayoutInflater inflater;
    private final LearningCatalog catalog;
    private final Consumer<String> onEdit;
    private final Consumer<String> onDelete;
    private WordSpeaker speaker;

    AdminTopicWordsAdapter(Context context, LearningCatalog catalog, List<String> wordIds,
            Consumer<String> onEdit, Consumer<String> onDelete) {
        super(context, R.layout.item_admin_word, wordIds);
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.catalog = catalog;
        this.onEdit = onEdit;
        this.onDelete = onDelete;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemAdminWordBinding row = recycled == null
                ? ItemAdminWordBinding.inflate(inflater, parent, false)
                : ItemAdminWordBinding.bind(recycled);
        String id = getItem(position);
        Entry entry = catalog.words.get(id);
        row.wordSummary.wordTitle.setText(WordContent.wordLabel(entry.word, entry.partOfSpeech));
        row.wordSummary.wordMeaning.setText(WordContent.summary(entry.meaning));
        row.wordSummary.wordBadges.setVisibility(View.GONE);
        row.btnSpeakWord.setOnClickListener(view -> {
            if (speaker == null) speaker = new WordSpeaker(context);
            speaker.speak(entry.word, false);
        });
        row.edit.setContentDescription(context.getString(R.string.catalog_edit) + " " + entry.word);
        row.edit.setOnClickListener(view -> onEdit.accept(id));
        row.delete.setContentDescription(context.getString(R.string.catalog_delete) + " " + entry.word);
        row.delete.setOnClickListener(view -> onDelete.accept(id));
        return row.getRoot();
    }

    void close() {
        if (speaker != null) {
            speaker.close();
            speaker = null;
        }
    }
}
