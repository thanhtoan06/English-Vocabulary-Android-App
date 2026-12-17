package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ItemSavedWordBinding;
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
        super(context, R.layout.item_saved_word, words);
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.store = store;
        this.onSpeak = onSpeak;
        this.onRemove = onRemove;
        this.onDetails = onDetails;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemSavedWordBinding row = recycled == null
                ? ItemSavedWordBinding.inflate(inflater, parent, false)
                : ItemSavedWordBinding.bind(recycled);
        Word word = getItem(position);
        row.wordSummary.wordTitle.setText(WordContent.wordLabel(word.english, word.partOfSpeech));
        row.wordSummary.wordMeaning.setText(word.summary());
        boolean hasStatus = VocabularyWordAdapter.bindStatus(
                context, row.wordSummary.wordStatus, store, word);
        row.wordSummary.wordBadges.setVisibility(hasStatus ? View.VISIBLE : View.GONE);
        row.savedPlay.setContentDescription(
                context.getString(R.string.saved_play) + " " + word.english);
        row.getRoot().setOnClickListener(onDetails == null
                ? null : view -> onDetails.accept(word));
        row.savedPlay.setOnClickListener(view -> onSpeak.accept(word));
        row.savedRemove.setContentDescription(
                context.getString(R.string.saved_remove) + " " + word.english);
        row.savedRemove.setOnClickListener(view -> onRemove.accept(word));
        return row.getRoot();
    }
}
