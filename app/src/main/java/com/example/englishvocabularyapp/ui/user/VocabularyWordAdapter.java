package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ItemVocabularyWordBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

final class VocabularyWordAdapter extends ArrayAdapter<Word> {
    private final LayoutInflater inflater;
    private final List<Boolean> selectedWords;
    private final VocabularyStore store;
    private final IntConsumer onSelect;
    private final Consumer<Word> onDetails;

    VocabularyWordAdapter(Context context, List<Word> words, VocabularyStore store,
            IntConsumer onSelect, Consumer<Word> onDetails) {
        this(context, words, null, store, onSelect, onDetails);
    }

    VocabularyWordAdapter(Context context, List<Word> words, List<Boolean> selectedWords,
            VocabularyStore store, IntConsumer onSelect, Consumer<Word> onDetails) {
        super(context, R.layout.item_vocabulary_word, words);
        this.inflater = LayoutInflater.from(context);
        this.selectedWords = selectedWords;
        this.store = store;
        this.onSelect = onSelect;
        this.onDetails = onDetails;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemVocabularyWordBinding row = recycled == null
                ? ItemVocabularyWordBinding.inflate(inflater, parent, false)
                : ItemVocabularyWordBinding.bind(recycled);
        Word word = getItem(position);
        row.wordSummary.wordTitle.setText(WordContent.wordLabel(word.english, word.partOfSpeech));
        row.wordSummary.wordMeaning.setText(word.summary());
        boolean hasStatus = bindStatus(getContext(), row.wordSummary.wordStatus, store, word);
        boolean selected = selectedWords != null && selectedWords.get(position);
        row.wordSummary.wordSelection.setVisibility(selected ? View.VISIBLE : View.GONE);
        row.wordSummary.wordBadges.setVisibility(
                hasStatus || selected ? View.VISIBLE : View.GONE);
        row.getRoot().setOnClickListener(onSelect == null
                ? null : view -> onSelect.accept(position));
        row.btnDetails.setOnClickListener(view -> onDetails.accept(word));
        return row.getRoot();
    }

    static boolean bindStatus(Context context, TextView label, VocabularyStore store, Word word) {
        if (store == null) {
            label.setVisibility(View.GONE);
            return false;
        }
        int text;
        int color;
        int background;
        switch (store.studyStatus(word)) {
            case MASTERED:
                text = R.string.saved_mastered;
                color = R.color.secondary;
                background = R.drawable.bg_word_status_mastered;
                break;
            case LEARNING:
                text = R.string.saved_learning;
                color = R.color.warning;
                background = R.drawable.bg_word_status_learning;
                break;
            default:
                text = R.string.saved_new;
                color = R.color.text_secondary;
                background = R.drawable.bg_word_status_new;
                break;
        }
        label.setText(text);
        label.setTextColor(context.getColor(color));
        label.setBackgroundResource(background);
        label.setVisibility(View.VISIBLE);
        return true;
    }
}
