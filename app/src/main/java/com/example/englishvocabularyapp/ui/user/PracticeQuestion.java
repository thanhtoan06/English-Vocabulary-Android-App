package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Một câu hỏi luyện tập. Lớp này tách riêng khỏi giao diện để bài Kiểm tra thử (Sang) dùng lại được:
 * PracticeQuestion.create(type, word, pool, store, random).
 */
final class PracticeQuestion {
    enum Type { EN_VI, VI_EN, FILL, LISTEN }

    final Type type;
    final Word word;
    /** Các đáp án (EN_VI, VI_EN, LISTEN). Rỗng với FILL. */
    final List<String> options;
    final int correctIndex;
    /** Chỉ dùng cho LISTEN: true = chọn từ tiếng Anh, false = chọn nghĩa tiếng Việt. */
    final boolean listenEnglish;
    /** Chỉ dùng cho FILL: câu ví dụ đã khuyết từ mục tiêu (có thể null). */
    final String blankExample;

    private PracticeQuestion(Type type, Word word, List<String> options, int correctIndex,
            boolean listenEnglish, String blankExample) {
        this.type = type;
        this.word = word;
        this.options = options;
        this.correctIndex = correctIndex;
        this.listenEnglish = listenEnglish;
        this.blankExample = blankExample;
    }

    static PracticeQuestion create(Type type, Word word, List<Word> pool, VocabularyStore store, Random random) {
        switch (type) {
            case EN_VI:
                return choice(type, word, pool, store, random, false);
            case VI_EN:
                return choice(type, word, pool, store, random, true);
            case LISTEN:
                return choice(type, word, pool, store, random, random.nextBoolean());
            default:
                return new PracticeQuestion(Type.FILL, word, Collections.emptyList(), -1, true,
                        blank(word));
        }
    }

    /** englishOptions = true: đáp án là từ tiếng Anh; false: đáp án là nghĩa tiếng Việt. */
    private static PracticeQuestion choice(Type type, Word word, List<Word> pool, VocabularyStore store,
            Random random, boolean englishOptions) {
        String correct = englishOptions ? word.english : word.summary();
        Set<String> used = new HashSet<>();
        used.add(normalize(correct));
        List<String> options = new ArrayList<>();
        collectWrong(options, used, word, pool, random, englishOptions);
        if (options.size() < 3) {
            collectWrong(options, used, word, store.allWords(), random, englishOptions);
        }
        options.add(correct);
        Collections.shuffle(options, random);
        return new PracticeQuestion(type, word, options, options.indexOf(correct), englishOptions, null);
    }

    private static void collectWrong(List<String> options, Set<String> used, Word word,
            List<Word> source, Random random, boolean englishOptions) {
        List<Word> candidates = new ArrayList<>(source);
        Collections.shuffle(candidates, random);
        // Ưu tiên từ cùng loại từ để đáp án gây nhiễu hợp lý (sort ổn định).
        candidates.sort((a, b) -> Boolean.compare(
                !a.partOfSpeech.equalsIgnoreCase(word.partOfSpeech),
                !b.partOfSpeech.equalsIgnoreCase(word.partOfSpeech)));
        for (Word candidate : candidates) {
            if (options.size() >= 3) return;
            if (candidate.id.equals(word.id)) continue;
            String text = englishOptions ? candidate.english : candidate.summary();
            if (text.trim().isEmpty() || !used.add(normalize(text))) continue;
            options.add(text);
        }
    }

    /** Tìm 1 câu ví dụ tiếng Anh chứa từ mục tiêu và thay bằng "_____". */
    private static String blank(Word word) {
        Pattern pattern = Pattern.compile("(?i)(?<![\\p{L}\\p{N}_])"
                + Pattern.quote(word.english.trim()) + "(?![\\p{L}\\p{N}_])");
        for (String sentence : WordContent.items(word.exampleEn)) {
            Matcher matcher = pattern.matcher(sentence);
            if (matcher.find()) return matcher.replaceFirst("_____");
        }
        return null;
    }

    static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).trim().replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }
}
