package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.TextView;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ItemVocabularyWordBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.WordSpeaker;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;

final class VocabularyWordAdapter extends ArrayAdapter<Word> {

    static final class MetaBadge {
        final String text;
        final boolean alert;

        MetaBadge(String text, boolean alert) {
            this.text = text;
            this.alert = alert;
        }
    }

    private final LayoutInflater inflater;
    private final List<Boolean> selectedWords;
    private final VocabularyStore store;
    private final IntConsumer onSelect;
    private final Consumer<Word> onDetails;
    private final Consumer<Word> onEdit;
    private final Consumer<Word> onDelete;
    private final Function<Word, MetaBadge> metaProvider;
    private WordSpeaker speaker;

    VocabularyWordAdapter(Context context, List<Word> words, VocabularyStore store,
            IntConsumer onSelect, Consumer<Word> onDetails) {
        this(context, words, null, store, onSelect, onDetails, null, null, null);
    }

    VocabularyWordAdapter(Context context, List<Word> words, VocabularyStore store,
            IntConsumer onSelect, Consumer<Word> onDetails,
            Consumer<Word> onEdit, Consumer<Word> onDelete) {
        this(context, words, null, store, onSelect, onDetails, onEdit, onDelete, null);
    }

    VocabularyWordAdapter(Context context, List<Word> words, VocabularyStore store,
            IntConsumer onSelect, Consumer<Word> onDetails, Function<Word, MetaBadge> metaProvider) {
        this(context, words, null, store, onSelect, onDetails, null, null, metaProvider);
    }

    VocabularyWordAdapter(Context context, List<Word> words, List<Boolean> selectedWords,
            VocabularyStore store, IntConsumer onSelect, Consumer<Word> onDetails) {
        this(context, words, selectedWords, store, onSelect, onDetails, null, null, null);
    }

    private VocabularyWordAdapter(Context context, List<Word> words, List<Boolean> selectedWords,
            VocabularyStore store, IntConsumer onSelect, Consumer<Word> onDetails,
            Consumer<Word> onEdit, Consumer<Word> onDelete,
            Function<Word, MetaBadge> metaProvider) {
        super(context, R.layout.item_vocabulary_word, words);
        this.inflater = LayoutInflater.from(context);
        this.selectedWords = selectedWords;
        this.store = store;
        this.onSelect = onSelect;
        this.onDetails = onDetails;
        this.onEdit = onEdit;
        this.onDelete = onDelete;
        this.metaProvider = metaProvider;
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
        MetaBadge meta = metaProvider == null ? null : metaProvider.apply(word);
        boolean hasMeta = meta != null && meta.text != null && !meta.text.trim().isEmpty();
        if (hasMeta) {
            row.wordSummary.wordMeta.setText(meta.text);
            row.wordSummary.wordMeta.setBackgroundResource(
                    meta.alert ? R.drawable.bg_pill_error : R.drawable.bg_pill_primary);
            row.wordSummary.wordMeta.setTextColor(
                    getContext().getColor(meta.alert ? R.color.error : R.color.primary));
            row.wordSummary.wordMeta.setVisibility(View.VISIBLE);
        } else {
            row.wordSummary.wordMeta.setVisibility(View.GONE);
        }
        boolean selected = selectedWords != null && selectedWords.get(position);
        row.wordSummary.wordSelection.setVisibility(selected ? View.VISIBLE : View.GONE);
        row.wordSummary.wordBadges.setVisibility(
                hasStatus || hasMeta || selected ? View.VISIBLE : View.GONE);
        row.getRoot().setOnClickListener(onSelect == null
                ? null : view -> onSelect.accept(position));
        row.btnSpeakWord.setOnClickListener(view -> {
            if (speaker == null) speaker = new WordSpeaker(getContext());
            speaker.speak(word.english, false);
        });
        bindSaveButton(getContext(), row.btnSaveWord, store, word, null);
        boolean canEdit = onEdit != null && VocabularyStore.isPersonalWord(word);
        boolean hasActions = canEdit || onDelete != null;
        row.btnEditWord.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        row.btnDeleteWord.setVisibility(onDelete != null ? View.VISIBLE : View.GONE);
        row.btnDetails.setVisibility(hasActions ? View.GONE : View.VISIBLE);
        if (canEdit) {
            row.btnEditWord.setOnClickListener(view -> onEdit.accept(word));
        } else {
            row.btnEditWord.setOnClickListener(null);
        }
        if (onDelete != null) {
            row.btnDeleteWord.setOnClickListener(view -> onDelete.accept(word));
        }
        row.btnDetails.setOnClickListener(view -> onDetails.accept(word));
        return row.getRoot();
    }

    void close() {
        if (speaker != null) {
            speaker.close();
            speaker = null;
        }
    }

    static void bindSaveButton(Context context, ImageButton button, VocabularyStore store,
                               Word word, Consumer<Word> onCustomToggle) {
        if (store == null) {
            button.setVisibility(View.GONE);
            return;
        }
        button.setVisibility(View.VISIBLE);
        boolean saved = store.isSaved(VocabularyStore.FAVORITES, word);
        applySaveStyle(context, button, saved, word);
        button.setOnClickListener(view -> {
            if (onCustomToggle != null) {
                onCustomToggle.accept(word);
            } else {
                boolean next = !store.isSaved(VocabularyStore.FAVORITES, word);
                store.setSaved(VocabularyStore.FAVORITES, word, next);
                applySaveStyle(context, button, next, word);
            }
        });
    }

    private static void applySaveStyle(Context context, ImageButton button, boolean saved, Word word) {
        button.setImageResource(saved ? R.drawable.ic_star : R.drawable.ic_star_outline);
        button.setBackgroundResource(saved ? R.drawable.bg_peach : R.drawable.bg_surface);
        button.setColorFilter(context.getColor(saved ? R.color.warning : R.color.text_hint));
        button.setContentDescription(context.getString(
                saved ? R.string.saved_remove : R.string.word_detail_save_short) + " " + word.english);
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
