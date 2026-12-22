package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

final class FlashcardSessionLauncher {

    private FlashcardSessionLauncher() {
    }

    static void launch(Context context, VocabularyStore store, List<Word> words) {
        launch(context, store, words, VocabularyStore.SOURCE_MIXED, "");
    }

    static void launch(Context context, VocabularyStore store, List<Word> words,
            String sourceType, String sourceName) {
        launch(context, store, words, sourceType, sourceName, true);
    }

    static void launch(Context context, VocabularyStore store, List<Word> words,
            String sourceType, String sourceName, boolean chooseWords) {
        if (context == null || store == null || words == null || words.isEmpty()) return;
        String safeType = sourceType == null ? VocabularyStore.SOURCE_MIXED : sourceType;
        String safeName = sourceName == null ? "" : sourceName;
        if (!chooseWords) {
            startFlashcard(context, store, words, safeType, safeName);
            return;
        }
        if (!(context instanceof AppCompatActivity)) {
            startFlashcard(context, store, words, safeType, safeName);
            return;
        }

        VocabularyWordSelection.showWords((AppCompatActivity) context,
                context.getString(R.string.vocabulary_pick_words_title),
                words, new LinkedHashSet<>(), 0, store, selection -> {
                    List<Word> chosen = new ArrayList<>();
                    for (Word word : words) {
                        if (selection.contains(word.id)) chosen.add(word);
                    }
                    if (!chosen.isEmpty()) startFlashcard(context, store, chosen, safeType, safeName);
                });
    }

    private static void startFlashcard(Context context, VocabularyStore store, List<Word> selection,
            String sourceType, String sourceName) {
        if (selection.isEmpty()) return;
        store.startSession(new ArrayList<>(selection), 0, sourceType, sourceName);
        context.startActivity(new Intent(context, FlashcardActivity.class));
    }
}
