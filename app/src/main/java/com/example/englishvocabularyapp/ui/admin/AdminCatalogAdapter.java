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
import com.example.englishvocabularyapp.databinding.ItemCatalogBinding;
import com.example.englishvocabularyapp.utils.WordSpeaker;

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
    private WordSpeaker speaker;

    AdminCatalogAdapter(Context context, LearningCatalog catalog, Map<String, Integer> topicWordCounts,
            List<String> ids, boolean words, Consumer<String> onEdit, Consumer<String> onDelete) {
        super(context, words ? R.layout.item_admin_word : R.layout.item_catalog, ids);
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
        String id = getItem(position);
        if (words) {
            ItemAdminWordBinding row = recycled != null && recycled.getTag() instanceof ItemAdminWordBinding
                    ? (ItemAdminWordBinding) recycled.getTag()
                    : ItemAdminWordBinding.inflate(inflater, parent, false);
            row.getRoot().setTag(row);
            Entry item = catalog.words.get(id);
            row.wordSummary.wordTitle.setText(WordContent.wordLabel(item.word, item.partOfSpeech));
            row.wordSummary.wordMeaning.setText(WordContent.summary(item.meaning));
            String topic = catalog.topics.get(item.topicId);
            boolean hasTopic = topic != null && !topic.trim().isEmpty();
            row.wordSummary.wordStatus.setVisibility(View.GONE);
            row.wordSummary.wordSelection.setVisibility(View.GONE);
            if (hasTopic) {
                row.wordSummary.wordMeta.setText(topic);
                row.wordSummary.wordMeta.setBackgroundResource(R.drawable.bg_pill_primary);
                row.wordSummary.wordMeta.setTextColor(context.getColor(R.color.primary));
                row.wordSummary.wordMeta.setVisibility(View.VISIBLE);
                row.wordSummary.wordBadges.setVisibility(View.VISIBLE);
            } else {
                row.wordSummary.wordMeta.setVisibility(View.GONE);
                row.wordSummary.wordBadges.setVisibility(View.GONE);
            }
            row.btnSpeakWord.setOnClickListener(view -> {
                if (speaker == null) speaker = new WordSpeaker(context);
                speaker.speak(item.word, false);
            });
            row.edit.setContentDescription(context.getString(R.string.catalog_edit) + " " + item.word);
            row.edit.setOnClickListener(view -> onEdit.accept(id));
            row.delete.setContentDescription(context.getString(R.string.catalog_delete) + " " + item.word);
            row.delete.setOnClickListener(view -> onDelete.accept(id));
            return row.getRoot();
        }

        ItemCatalogBinding row = recycled != null && recycled.getTag() instanceof ItemCatalogBinding
                ? (ItemCatalogBinding) recycled.getTag()
                : ItemCatalogBinding.inflate(inflater, parent, false);
        row.getRoot().setTag(row);
        row.icon.setImageResource(R.drawable.ic_folder);
        row.title.setText(catalog.topics.get(id));
        row.detail.setText(context.getString(R.string.catalog_word_count,
                topicWordCounts.getOrDefault(id, 0)));
        row.edit.setContentDescription(context.getString(R.string.catalog_edit) + " " + row.title.getText());
        row.edit.setOnClickListener(view -> onEdit.accept(id));
        row.delete.setContentDescription(context.getString(R.string.catalog_delete) + " " + row.title.getText());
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
