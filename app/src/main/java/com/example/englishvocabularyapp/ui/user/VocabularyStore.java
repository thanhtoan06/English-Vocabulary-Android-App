package com.example.englishvocabularyapp.ui.user;

import static com.example.englishvocabularyapp.ui.user.LearningData.DECKS;
import static com.example.englishvocabularyapp.ui.user.LearningData.PROGRESS;
import static com.example.englishvocabularyapp.ui.user.LearningData.SAVED;
import static com.example.englishvocabularyapp.ui.user.LearningData.SESSIONS;
import static com.example.englishvocabularyapp.ui.user.LearningData.WORDS;
import static com.example.englishvocabularyapp.ui.user.LearningData.fields;
import static com.example.englishvocabularyapp.ui.user.LearningData.key;

import android.content.Context;

import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.WordContent;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class VocabularyStore {
    static final String FAVORITES = "favorites";
    static final String RECENT = SESSIONS + "/flashcard";
    static final String SELECTED = SESSIONS + "/selection";
    static final String SOURCE_DECK = "deck";
    static final String SOURCE_TOPIC = "topic";
    static final String SOURCE_FAVORITES = "favorites";
    static final String SOURCE_DAILY = "daily";
    static final String SOURCE_LIBRARY = "library";
    static final String SOURCE_MIXED = "mixed";
    final LearningData data;
    final DeckFolders folders;
    volatile List<Word> words;
    private volatile List<Word> dailyCatalogWords = Collections.emptyList();

    VocabularyStore(Context context) {
        data = LearningData.open(context);
        folders = new DeckFolders(data);
        reload();
    }

    void reload() {
        List<Word> catalogWords = readWords();
        List<Word> dailyWords = new ArrayList<>(catalogWords);
        dailyWords.sort(java.util.Comparator.comparing(item -> item.id));
        dailyCatalogWords = Collections.unmodifiableList(dailyWords);
        List<Word> combined = new ArrayList<>(catalogWords);
        List<Word> imported = new ArrayList<>();
        for (Map<String, Object> record : data.list(WORDS)) {
            if ("csv".equals(record.get("source"))) imported.add(decode(record));
        }
        imported.sort(java.util.Comparator.comparing(item -> item.id));
        combined.addAll(imported);
        words = Collections.unmodifiableList(combined);
    }

    static List<Word> readWords() {
        LearningCatalog catalog = CatalogRepository.current();
        if (catalog == null) return Collections.emptyList();
        List<Word> result = new ArrayList<>(catalog.words.size());
        catalog.words.forEach((id, item) -> result.add(new Word(id, catalog.topics.get(item.topicId),
                item.word, item.meaning, item.ipa, item.partOfSpeech, item.exampleEn, item.exampleVi)));
        return result;
    }

    private static String text(Map<String, Object> row, String field) {
        return row != null && row.get(field) instanceof String ? (String) row.get(field) : "";
    }

    private static long number(Map<String, Object> row, String field, long fallback) {
        Object value = row == null ? null : row.get(field);
        return value instanceof Number ? ((Number) value).longValue() : fallback;
    }

    private static List<String> ids(Map<String, Object> row) {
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

    private static Word decode(Map<String, Object> row) {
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

    int importWords(List<Word> incoming, String deckName) throws IOException {
        synchronized (data) {
            Map<String, Word> existing = new HashMap<>();
            for (Word item : allWords()) existing.put(identity(item), item);
            Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
            String deck = deckName == null ? null : deckKey(deckName);
            Map<String, Object> row = deck == null ? null : data.get(deck);
            if (deck != null && row == null) throw new IOException("Bộ từ đã bị xóa.");
            Set<String> members = new java.util.LinkedHashSet<>(ids(row));
            int count = 0;
            for (Word item : incoming) {
                String match = identity(item);
                Word known = existing.get(match);
                boolean fresh = known == null;
                if (fresh) {
                    known = imported(item);
                    existing.put(match, known);
                    changes.put(key(WORDS, known.id), encode(known, "csv"));
                }
                if (deck == null ? fresh : members.add(known.id)) count++;
            }
            if (existing.size() > VocabularyCsv.MAX_ROWS) throw new IOException("Kho từ vượt quá 5.000 từ.");
            if (deck != null) changes.put(deck, withMembers(row, members));
            data.write(changes);
            reload();
            return count;
        }
    }

    void exportCsv(Writer writer, String name) throws IOException {
        VocabularyCsv.write(writer, name == null ? allWords() : savedWords(deckKey(name)));
    }

    void scheduleReview(Word word, int days) {
        data.put(key(PROGRESS, word.id), fields("wordId", word.id, "dueDay", StudyClock.today() + days,
                "rating", (long) days, "status", days == 7 ? "mastered" : "learning",
                "reviewedAt", System.currentTimeMillis()));
    }

    List<Word> reviewed(boolean masteredOnly) {
        List<Word> result = new ArrayList<>();
        long today = StudyClock.today();
        for (Word word : allWords()) {
            Map<String, Object> review = data.get(key(PROGRESS, word.id));
            if (review == null) continue;
            if (masteredOnly ? "mastered".equals(text(review, "status"))
                    : today == StudyClock.dayOf(number(review, "reviewedAt", 0))) result.add(word);
        }
        return result;
    }

    List<Word> difficultWords(List<Word> source) {
        return DifficultWordSelection.select(source, word ->
                number(data.get(key(PROGRESS, word.id)), "rating", 0));
    }

    boolean hasStudied(Word word) {
        return studyStatus(word) != StudyStatus.NOT_STUDIED;
    }

    boolean mastered(Word word) {
        return studyStatus(word) == StudyStatus.MASTERED;
    }

    int firstUnstudiedIndex(List<Word> words) {
        for (int i = 0; i < words.size(); i++) {
            if (!hasStudied(words.get(i))) return i;
        }
        return -1;
    }

    StudyStatus studyStatus(Word word) {
        Map<String, Object> progress = data.get(key(PROGRESS, word.id));
        if (progress == null) return StudyStatus.NOT_STUDIED;
        return "mastered".equals(text(progress, "status"))
                ? StudyStatus.MASTERED : StudyStatus.LEARNING;
    }

    List<Word> dueWords() {
        return dueOnDay(StudyClock.today());
    }

    List<Word> dueOnDay(long day) {
        long today = StudyClock.today();
        List<Word> result = new ArrayList<>();
        for (Word word : allWords()) {
            long dueDay = dueDay(word);
            if (day == today ? dueDay <= today : dueDay == day) result.add(word);
        }
        if (day == today) {
            result.sort((a, b) -> Long.compare(dueDay(a), dueDay(b)));
        }
        return result;
    }

    long dueDay(Word word) {
        return number(data.get(key(PROGRESS, word.id)), "dueDay", Long.MAX_VALUE);
    }

    long overdueDays(Word word) {
        long due = dueDay(word);
        long today = StudyClock.today();
        return due < today ? today - due : 0L;
    }

    private void saveSelection(String path, List<Word> items, int index) {
        List<String> selection = new ArrayList<>();
        for (Word item : items) selection.add(item.id);
        data.put(path, fields("wordIds", selection, "index", (long) index));
    }

    void saveSession(List<Word> items, int index, String sourceType, String sourceName,
                     Map<String, Integer> ratings) {
        List<String> selection = new ArrayList<>();
        StringBuilder scores = new StringBuilder(items.size());
        for (Word item : items) {
            selection.add(item.id);
            Integer days = ratings.get(item.id);
            scores.append(days == null ? 0 : days);
        }
        data.put(RECENT, fields(
                "wordIds", selection,
                "ratings", scores.toString(),
                "index", (long) index,
                "sourceType", sourceType == null ? "" : sourceType,
                "sourceName", sourceName == null ? "" : sourceName));
    }

    Map<String, Integer> sessionRatings(List<Word> items) {
        Map<String, Object> session = data.get(RECENT);
        List<String> original = ids(session);
        String scores = text(session, "ratings");
        Set<String> active = new HashSet<>();
        for (Word item : items) active.add(item.id);
        Map<String, Integer> ratings = new HashMap<>();
        for (int i = 0; i < original.size() && i < scores.length(); i++) {
            int days = scores.charAt(i) - '0';
            String id = original.get(i);
            if (active.contains(id) && (days == 1 || days == 3 || days == 7)) {
                ratings.put(id, days);
            }
        }
        return ratings;
    }

    void startSession(List<Word> selection, int index, String sourceType, String sourceName) {
        saveSession(selection, index, sourceType, sourceName, Collections.emptyMap());
    }

    void clearSession() {
        startSession(Collections.emptyList(), 0, "", "");
    }

    String lastSourceType() {
        return text(data.get(RECENT), "sourceType");
    }

    String lastSourceName() {
        return text(data.get(RECENT), "sourceName");
    }

    int lastIndex() {
        Map<String, Object> session = data.get(RECENT);
        int index = (int) number(session, "index", 0);
        Set<String> known = new HashSet<>();
        for (Word word : allWords()) known.add(word.id);
        List<String> original = ids(session);
        int position = 0;
        for (int i = 0; i < index && i < original.size(); i++) {
            if (known.contains(original.get(i))) position++;
        }
        return position;
    }

    void setPracticeWords(List<Word> selection) {
        saveSelection(SELECTED, selection, 0);
    }

    List<Word> practiceWords() {
        return selection(SELECTED);
    }

    List<Word> lastWords() {
        return selection(RECENT);
    }

    private List<Word> selection(String path) {
        return wordsForIds(ids(data.get(path)));
    }

    List<Word> wordsForIds(List<String> wordIds) {
        Map<String, Word> lookup = new HashMap<>();
        for (Word word : allWords()) lookup.put(word.id, word);
        List<Word> result = new ArrayList<>();
        for (String id : wordIds) {
            Word word = lookup.get(id);
            if (word != null) result.add(word);
        }
        return result;
    }

    int dayIndex() {
        return DailyVocabularySchedule.dayIndex(dailyCatalogWords.size(), StudyClock.today());
    }

    List<Word> dailyWords(int day) {
        return DailyVocabularySchedule.wordsForDay(dailyCatalogWords, day);
    }

    static String deckKey(String name) {
        return key(DECKS, name.toLowerCase(Locale.ROOT));
    }

    List<String> decks() {
        List<String> result = new ArrayList<>();
        for (Map<String, Object> deck : data.list(DECKS)) result.add(text(deck, "name"));
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    int deckSize(String name) {
        return ids(data.get(deckKey(name))).size();
    }

    String deckDescription(String name) {
        return text(data.get(deckKey(name)), "description");
    }

    String deckFolder(String name) {
        return text(data.get(deckKey(name)), "folder");
    }

    private static Map<String, Object> withMembers(Map<String, Object> deck, Set<String> members) {
        Map<String, Object> updated = new HashMap<>(deck);
        updated.put("wordIds", new ArrayList<>(members));
        return updated;
    }

    boolean saveDeck(String oldName, String name, String description, String folder) {
        synchronized (data) {
            String target = deckKey(name);
            String previous = oldName == null ? null : deckKey(oldName);
            if (name.isEmpty() || (!target.equals(previous) && data.get(target) != null)
                    || (previous != null && data.get(previous) == null)) return false;
            Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
            if (previous != null && !previous.equals(target)) changes.put(previous, null);
            changes.put(target, fields("name", name, "description", description,
                    "folder", folders.resolve(folder, changes), "wordIds", ids(data.get(previous))));
            data.write(changes);
            return true;
        }
    }

    int copyWordsToDeck(String sourceName, String targetName, List<Word> selected) throws IOException {
        synchronized (data) {
            if (sourceName.equals(targetName)) throw new IOException("Chọn bộ đích khác bộ nguồn.");
            Map<String, Object> target = data.get(deckKey(targetName));
            if (target == null || data.get(deckKey(sourceName)) == null) {
                throw new IOException("Bộ từ đã bị xóa. Hãy chọn lại.");
            }
            Set<String> sourceIds = new HashSet<>(ids(data.get(deckKey(sourceName))));
            List<Word> valid = new ArrayList<>();
            for (Word word : selected) {
                if (!sourceIds.contains(word.id)) throw new IOException("Danh sách từ đã thay đổi. Hãy chọn lại.");
                valid.add(word);
            }
            List<Word> additions = DeckWordTools.additions(savedWords(deckKey(targetName)), valid);
            Set<String> members = new java.util.LinkedHashSet<>(ids(target));
            for (Word word : additions) members.add(word.id);
            if (!additions.isEmpty()) {
                Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
                changes.put(deckKey(targetName), withMembers(target, members));
                data.write(changes);
            }
            return additions.size();
        }
    }

    void deleteDeck(String name) {
        synchronized (data) {
            String path = deckKey(name);
            Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
            changes.put(path, null);
            removeUnused(changes, ids(data.get(path)), path);
            data.write(changes);
        }
    }

    List<Word> allWords() {
        List<Word> result = new ArrayList<>(words);
        for (Map<String, Object> row : data.list(WORDS)) {
            if ("manual".equals(row.get("source"))) result.add(decode(row));
        }
        return result;
    }

    static boolean isPersonalWord(Word word) {
        return word != null && word.id.startsWith("@custom:");
    }

    void savePersonalWord(String deck, Word existing, String english, String meaning, String ipa,
            String part, String exampleEn, String exampleVi) throws IOException {
        synchronized (data) {
            Map<String, Object> row = data.get(deck);
            if (row == null) throw new IOException("Bộ từ đã bị xóa.");
            if (existing != null && !isPersonalWord(existing)) {
                throw new IOException("Chỉ có thể chỉnh sửa từ tự tạo.");
            }
            boolean editing = existing != null;
            if (!editing && allWords().size() >= VocabularyCsv.MAX_ROWS) throw new IOException("Kho từ đã đầy.");
            String id = editing ? existing.id : "@custom:" + UUID.randomUUID();
            if (part.isEmpty()) throw new IOException("Vui lòng nhập loại từ.");
            try {
                meaning = WordContent.encode(meaning);
                exampleEn = WordContent.encode(exampleEn);
                exampleVi = WordContent.encode(exampleVi);
                WordContent.validateExamples(exampleEn, exampleVi);
            } catch (IllegalArgumentException e) {
                throw new IOException(e.getMessage(), e);
            }
            if (meaning.length() > 4096 || exampleEn.length() > 4096 || exampleVi.length() > 4096) {
                throw new IOException("Nội dung mỗi trường không được vượt quá 4.096 ký tự.");
            }
            Word word = new Word(id, "Từ cá nhân", english, meaning, ipa, part, exampleEn, exampleVi);
            Set<String> members = new java.util.LinkedHashSet<>(ids(row));
            if (existing != null) members.remove(existing.id);
            members.add(id);
            Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
            changes.put(key(WORDS, id), encode(word, "manual"));
            changes.put(deck, withMembers(row, members));
            data.write(changes);
        }
    }

    private void removeUnused(Map<String, Map<String, Object>> changes, List<String> removed, String skip) {
        Set<String> retained = new HashSet<>();
        for (Map<String, Object> row : data.list(DECKS)) {
            if (!deckKey(text(row, "name")).equals(skip)) retained.addAll(ids(row));
        }
        for (String id : removed) {
            if (id.startsWith("@custom:") && !retained.contains(id)
                    && data.get(key(SAVED, id)) == null && data.get(key(PROGRESS, id)) == null) {
                changes.put(key(WORDS, id), null);
            }
        }
    }

    List<Word> savedWords(String path) {
        Set<String> selected = new HashSet<>();
        if (FAVORITES.equals(path)) {
            for (Map<String, Object> row : data.list(SAVED)) selected.add(text(row, "wordId"));
        } else {
            selected.addAll(ids(data.get(path)));
        }
        List<Word> result = new ArrayList<>();
        for (Word word : allWords()) if (selected.contains(word.id)) result.add(word);
        return result;
    }

    boolean isSaved(String path, Word word) {
        return FAVORITES.equals(path) ? data.get(key(SAVED, word.id)) != null
                : ids(data.get(path)).contains(word.id);
    }

    void setSaved(String path, Word word, boolean saved) {
        synchronized (data) {
            if (FAVORITES.equals(path)) {
                data.put(key(SAVED, word.id), saved ? fields("wordId", word.id) : null);
                return;
            }
            Map<String, Object> row = data.get(path);
            if (row == null) return;
            Set<String> members = new java.util.LinkedHashSet<>(ids(row));
            Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
            if (saved) members.add(word.id);
            else {
                members.remove(word.id);
                removeUnused(changes, Collections.singletonList(word.id), path);
            }
            changes.put(path, withMembers(row, members));
            data.write(changes);
        }
    }

    static final class Word {
        final String id;
        final String topic;
        final String english;
        final String meaning;
        final String ipa;
        final String partOfSpeech;
        final String exampleEn;
        final String exampleVi;

        Word(String topic, String english, String meaning, String ipa, String partOfSpeech,
                String exampleEn, String exampleVi) {
            this(english, topic, english, meaning, ipa, partOfSpeech, exampleEn, exampleVi);
        }

        Word(String id, String topic, String english, String meaning, String ipa,
                String partOfSpeech, String exampleEn, String exampleVi) {
            this.id = id;
            this.topic = topic;
            this.english = english;
            this.meaning = meaning;
            this.ipa = ipa;
            this.partOfSpeech = partOfSpeech;
            this.exampleEn = exampleEn;
            this.exampleVi = exampleVi;
        }

        String summary() {
            return WordContent.summary(meaning);
        }

        String translation() {
            StringBuilder text = new StringBuilder();
            if (!ipa.isEmpty()) {
                text.append('/').append(ipa).append("/ ");
            }
            if (!partOfSpeech.isEmpty()) {
                text.append('(').append(partOfSpeech).append(')');
            }
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(WordContent.meanings(meaning));
            String examples = WordContent.examples(exampleEn, exampleVi);
            if (!examples.isEmpty()) text.append("\n\n").append(examples);
            return text.toString();
        }
    }

    enum StudyStatus {
        NOT_STUDIED,
        LEARNING,
        MASTERED
    }
}
