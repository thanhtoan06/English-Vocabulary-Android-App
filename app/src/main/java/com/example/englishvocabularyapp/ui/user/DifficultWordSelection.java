package com.example.englishvocabularyapp.ui.user;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

final class DifficultWordSelection {
    private DifficultWordSelection() { }

    static <T> List<T> select(List<T> source, ToLongFunction<T> latestRating) {
        List<T> result = new ArrayList<>();
        for (T word : source) {
            long rating = latestRating.applyAsLong(word);
            if (rating == 1 || rating == 3) result.add(word);
        }
        return result;
    }
}
