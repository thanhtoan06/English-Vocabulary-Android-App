package com.example.englishvocabularyapp.ui.user;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToLongFunction;

final class DeckWordTools {
    private DeckWordTools() { }

    private static String normalized(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).trim()
                .replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static List<VocabularyStore.Word> additions(List<VocabularyStore.Word> target,
            List<VocabularyStore.Word> incoming) {
        Set<String> keys = new HashSet<>();
        Set<String> ids = new HashSet<>();
        for (VocabularyStore.Word word : target) { keys.add(key(word)); ids.add(word.id); }
        List<VocabularyStore.Word> result = new ArrayList<>();
        for (VocabularyStore.Word word : incoming) {
            if (!ids.contains(word.id) && keys.add(key(word))) {
                result.add(word);
                ids.add(word.id);
            }
        }
        return result;
    }

    private static String key(VocabularyStore.Word word) {
        String english = normalized(word.english);
        return english.length() + ":" + english + normalized(word.meaning);
    }

    static List<VocabularyStore.Word> byDue(List<VocabularyStore.Word> words,
            ToLongFunction<VocabularyStore.Word> due) {
        List<VocabularyStore.Word> sorted = new ArrayList<>(words);
        sorted.sort((left, right) -> Long.compare(due.applyAsLong(left), due.applyAsLong(right)));
        return sorted;
    }
}
