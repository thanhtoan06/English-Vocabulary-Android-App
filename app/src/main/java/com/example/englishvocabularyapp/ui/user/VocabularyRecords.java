package com.example.englishvocabularyapp.ui.user;

import static com.example.englishvocabularyapp.ui.user.LearningData.fields;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

final class VocabularyRecords {
    private VocabularyRecords() {}

    static String text(Map<String, Object> row, String field) {
        return row != null && row.get(field) instanceof String ? (String) row.get(field) : "";
    }

    static long number(Map<String, Object> row, String field, long fallback) {
        Object value = row == null ? null : row.get(field);
        return value instanceof Number ? ((Number) value).longValue() : fallback;
    }

    static List<String> ids(Map<String, Object> row) {
        List<String> result = new ArrayList<>();
        Object value = row == null ? null : row.get("wordIds");
        if (value instanceof List) {
            for (Object id : (List<?>) value) {
                if (id instanceof String) result.add((String) id);
            }
        }
        return result;
    }

    static Map<String, Object> encode(Word item, String source) {
        return fields("id", item.id, "source", source, "topic", item.topic, "word", item.english,
                "meaning", item.meaning, "ipa", item.ipa, "partOfSpeech", item.partOfSpeech,
                "exampleEn", item.exampleEn, "exampleVi", item.exampleVi);
    }

    static Word decode(Map<String, Object> row) {
        return new Word(text(row, "id"), text(row, "topic"), text(row, "word"), text(row, "meaning"),
                text(row, "ipa"), text(row, "partOfSpeech"), text(row, "exampleEn"), text(row, "exampleVi"));
    }

    static String identity(Word item) {
        String key = item.topic + "\n" + item.english + "\n" + item.partOfSpeech + "\n" + item.meaning;
        return Normalizer.normalize(key, Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                .replaceAll("[ \\t]+", " ");
    }

    static Word imported(Word word) {
        String id = "@csv:" + UUID.nameUUIDFromBytes(identity(word).getBytes(StandardCharsets.UTF_8));
        return new Word(id, word.topic, word.english, word.meaning, word.ipa, word.partOfSpeech,
                word.exampleEn, word.exampleVi);
    }
}
