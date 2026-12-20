package com.example.englishvocabularyapp.ui.user;

import static com.example.englishvocabularyapp.ui.user.LearningData.LEECH;
import static com.example.englishvocabularyapp.ui.user.LearningData.fields;
import static com.example.englishvocabularyapp.ui.user.LearningData.key;

import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sổ tay từ hay sai (Leech Words).
 * Màn luyện tập (và bài kiểm tra thử của Sang) gọi {@link #recordWrong(Word)} mỗi khi người dùng trả lời sai.
 */
final class LeechStore {
    private final VocabularyStore store;

    LeechStore(VocabularyStore store) {
        this.store = store;
    }

    /** Tăng số lần sai của từ lên 1 (tự đồng bộ Firebase qua LearningData). */
    void recordWrong(Word word) {
        String path = key(LEECH, word.id);
        Map<String, Object> row = store.data.get(path);
        long count = number(row == null ? null : row.get("wrongCount"));
        store.data.put(path, fields("wordId", word.id, "wrongCount", count + 1,
                "lastWrongAt", System.currentTimeMillis()));
    }

    /** Xóa từ khỏi sổ tay từ hay sai. */
    void remove(Word word) {
        store.data.put(key(LEECH, word.id), null);
    }

    /** Danh sách từ hay sai, từ sai nhiều nhất xuống ít nhất. */
    List<Entry> entries() {
        Map<String, Word> lookup = new HashMap<>();
        for (Word word : store.allWords()) lookup.put(word.id, word);
        List<Entry> result = new ArrayList<>();
        for (Map<String, Object> row : store.data.list(LEECH)) {
            Object id = row.get("wordId");
            Word word = id instanceof String ? lookup.get((String) id) : null;
            if (word == null) continue;
            result.add(new Entry(word, number(row.get("wrongCount"))));
        }
        result.sort((a, b) -> Long.compare(b.wrongCount, a.wrongCount));
        return result;
    }

    int count() {
        return entries().size();
    }

    private static long number(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    static final class Entry {
        final Word word;
        final long wrongCount;

        Entry(Word word, long wrongCount) {
            this.word = word;
            this.wrongCount = wrongCount;
        }
    }
}
