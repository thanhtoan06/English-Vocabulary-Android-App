package com.example.englishvocabularyapp.catalog;

import java.text.Normalizer;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class LearningCatalog {
    private final Map<String, String> topicNames = new LinkedHashMap<>();
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, String> topicIds = new HashMap<>();
    private final Map<String, String> wordIds = new HashMap<>();
    public final Map<String, String> topics = Collections.unmodifiableMap(topicNames);
    public final Map<String, Entry> words = Collections.unmodifiableMap(entries);

    LearningCatalog() {
    }

    public LearningCatalog copy() {
        LearningCatalog result = new LearningCatalog();
        result.topicNames.putAll(topics);
        result.entries.putAll(words);
        result.topicIds.putAll(topicIds);
        result.wordIds.putAll(wordIds);
        return result;
    }

    private static String key(String value) {
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    public static String searchKey(String value) {
        return Normalizer.normalize(key(value), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd');
    }

    private static String required(String label, String text, int max) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Thiếu " + label + ".");
        }
        String value = text.trim();
        if (value.length() > max || value.matches("(?s).*\\p{Cntrl}.*")) {
            throw new IllegalArgumentException("Trường " + label + " chỉ nhận một dòng, tối đa "
                    + max + " ký tự.");
        }
        return value;
    }

    public String putTopic(String id, String name) {
        name = required("tên chủ đề", name, 100);
        String key = key(name);
        String existing = topicIds.get(key);
        if (existing != null && !existing.equals(id)) {
            throw new IllegalArgumentException("Tên chủ đề đã tồn tại.");
        }
        if (id == null) {
            id = "t_" + UUID.randomUUID();
        }
        String old = topicNames.put(id, name);
        if (old != null) {
            topicIds.remove(key(old));
        }
        topicIds.put(key, id);
        return id;
    }

    String findOrAddTopic(String name) {
        String id = topicIds.get(key(name));
        return id != null ? id : putTopic(null, name);
    }

    public void putWord(String id, Entry entry) {
        if (!topics.containsKey(entry.topicId)) {
            throw new IllegalArgumentException("Chủ đề không tồn tại.");
        }
        String existing = wordIds.get(entry.key);
        if (existing != null && !existing.equals(id)) {
            throw new IllegalArgumentException("Từ “" + entry.word + "” đã có cùng loại từ và nghĩa trong chủ đề.");
        }
        if (id == null) {
            id = "w_" + UUID.randomUUID();
        }
        Entry old = entries.put(id, entry);
        if (old != null) {
            wordIds.remove(old.key);
        }
        wordIds.put(entry.key, id);
    }

    public void deleteWord(String id) {
        Entry old = entries.remove(id);
        if (old != null) {
            wordIds.remove(old.key);
        }
    }

    public void deleteTopic(String id) {
        topicIds.remove(key(topicNames.remove(id)));
        entries.values().removeIf(entry -> {
            if (!id.equals(entry.topicId)) {
                return false;
            }
            wordIds.remove(entry.key);
            return true;
        });
    }

    public static final class Entry {
        public final String topicId;
        public final String word;
        public final String meaning;
        public final String ipa;
        public final String partOfSpeech;
        public final String exampleEn;
        public final String exampleVi;
        public final String searchText;
        private final String key;

        public Entry(String topicId, String word, String meaning, String ipa,
                     String partOfSpeech, String exampleEn, String exampleVi) {
            this.topicId = required("mã chủ đề", topicId, 128);
            this.word = required("từ tiếng Anh", word, 120);
            this.meaning = required("nghĩa tiếng Việt", WordContent.encode(meaning), 500);
            this.ipa = required("phiên âm IPA", ipa, 200);
            this.partOfSpeech = required("loại từ", partOfSpeech, 60);
            this.exampleEn = required("ví dụ tiếng Anh", WordContent.encode(exampleEn), 600);
            this.exampleVi = required("bản dịch tiếng Việt", WordContent.encode(exampleVi), 600);
            WordContent.validateExamples(this.exampleEn, this.exampleVi);
            key = topicId + "\n" + key(this.word) + "\n" + key(this.partOfSpeech) + "\n" + key(this.meaning);
            searchText = searchKey(this.word + " " + this.meaning);
        }
    }
}
