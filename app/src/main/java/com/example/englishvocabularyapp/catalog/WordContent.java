package com.example.englishvocabularyapp.catalog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class WordContent {
    private static final String SEPARATOR = " || ";

    private WordContent() {
    }

    public static String encode(String input) {
        if (input == null || input.trim().isEmpty()) return "";
        StringBuilder result = new StringBuilder();
        for (String part : input.trim().split("\\r?\\n|\\|\\|", -1)) {
            String item = part.trim();
            if (item.isEmpty()) throw new IllegalArgumentException("Không để dòng trống giữa các mục.");
            if (result.length() > 0) result.append(SEPARATOR);
            result.append(item);
        }
        return result.toString();
    }

    public static List<String> items(String text) {
        if (text == null || text.trim().isEmpty()) return Collections.emptyList();
        List<String> items = new ArrayList<>();
        for (String part : text.split("\\r?\\n|\\|\\|")) {
            if (!part.trim().isEmpty()) items.add(part.trim());
        }
        return Collections.unmodifiableList(items);
    }

    public static void validateExamples(String english, String vietnamese) {
        if (items(english).size() != items(vietnamese).size()) {
            throw new IllegalArgumentException("Mỗi câu tiếng Anh cần một bản dịch tiếng Việt tương ứng.");
        }
    }

    private static String join(String separator, List<String> items) {
        StringBuilder result = new StringBuilder();
        for (String item : items) {
            if (result.length() > 0) result.append(separator);
            result.append(item);
        }
        return result.toString();
    }

    public static String edit(String value) {
        return join("\n", items(value));
    }

    public static String summary(String value) {
        return join(" · ", items(value));
    }

    public static String wordLabel(String word, String partOfSpeech) {
        return partOfSpeech == null || partOfSpeech.trim().isEmpty()
                ? word : word + " (" + partOfSpeech.trim() + ")";
    }

    public static String meanings(String value) {
        List<String> items = items(value);
        if (items.size() <= 1) return summary(value);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) result.append('\n');
            result.append(i + 1).append(". ").append(items.get(i));
        }
        return result.toString();
    }

    public static String examples(String english, String vietnamese) {
        List<String> en = items(english);
        List<String> vi = items(vietnamese);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < Math.max(en.size(), vi.size()); i++) {
            if (i > 0) result.append("\n\n");
            if (i < en.size()) result.append(en.get(i));
            if (i < vi.size()) {
                if (i < en.size()) result.append('\n');
                result.append(vi.get(i));
            }
        }
        return result.toString();
    }
}
