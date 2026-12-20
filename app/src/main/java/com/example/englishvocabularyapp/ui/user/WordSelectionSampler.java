package com.example.englishvocabularyapp.ui.user;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

final class WordSelectionSampler {
    private WordSelectionSampler() {}

    static <T> List<T> pick(List<T> source, Function<T, String> id, Set<String> alreadyChosen,
            int limit, Random random) {
        Map<String, T> available = new LinkedHashMap<>();
        for (T item : source) {
            String key = id.apply(item);
            if (!alreadyChosen.contains(key)) available.putIfAbsent(key, item);
        }
        List<T> shuffled = new ArrayList<>(available.values());
        Collections.shuffle(shuffled, random);
        return new ArrayList<>(shuffled.subList(0, Math.min(Math.max(0, limit), shuffled.size())));
    }
}
