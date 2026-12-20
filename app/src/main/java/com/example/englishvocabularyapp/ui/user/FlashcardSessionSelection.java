package com.example.englishvocabularyapp.ui.user;

import java.util.ArrayList;
import java.util.List;

final class FlashcardSessionSelection {
    private FlashcardSessionSelection() { }

    static <T> List<T> first(List<T> words, int limit) {
        if (limit <= 0) throw new IllegalArgumentException("Card count must be positive");
        return new ArrayList<>(words.subList(0, Math.min(limit, words.size())));
    }
}
