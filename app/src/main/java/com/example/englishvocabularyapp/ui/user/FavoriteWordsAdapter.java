package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ItemVocabularyWordBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import java.util.List;
import java.util.function.Consumer;

final class FavoriteWordsAdapter extends ArrayAdapter<Word> {
    private final Context context;
    private final LayoutInflater inflater;
    private final VocabularyStore store;
    private final Consumer<Word> onSpeak;
    private final Consumer<Word> onRemove;
    private final Consumer<Word> onDetails;

    FavoriteWordsAdapter(Context context, List<Word> words, VocabularyStore store,
            Consumer<Word> onSpeak, Consumer<Word> onRemove, Consumer<Word> onDetails) {
        super(context, R.layout.item_vocabulary_word, words);
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.store = store;
        this.onSpeak = onSpeak;
        this.onRemove = onRemove;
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
        boolean hasStatus = VocabularyWordAdapter.bindStatus(
                context, row.wordSummary.wordStatus, store, word);
        row.wordSummary.wordMeta.setVisibility(View.GONE);
        row.wordSummary.wordSelection.setVisibility(View.GONE);
        row.wordSummary.wordBadges.setVisibility(hasStatus ? View.VISIBLE : View.GONE);
        row.btnSpeakWord.setContentDescription(
                context.getString(R.string.saved_play) + " " + word.english);
        row.btnSpeakWord.setOnClickListener(view -> onSpeak.accept(word));
        row.btnSaveWord.setVisibility(View.GONE);
        row.btnEditWord.setVisibility(View.GONE);
        row.btnDeleteWord.setVisibility(View.VISIBLE);
        row.btnDeleteWord.setContentDescription(
                context.getString(R.string.saved_remove) + " " + word.english);
        row.btnDeleteWord.setOnClickListener(view -> onRemove.accept(word));
        row.btnDetails.setVisibility(View.VISIBLE);
        row.btnDetails.setOnClickListener(onDetails == null
                ? null : view -> onDetails.accept(word));
        row.getRoot().setOnClickListener(onDetails == null
                ? null : view -> onDetails.accept(word));
        return row.getRoot();
    }
}
