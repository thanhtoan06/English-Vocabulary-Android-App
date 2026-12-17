package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;

final class VocabularyStore {
    private static final int WORDS_PER_DAY = 10;
    private static final long MILLIS_PER_DAY = 86_400_000L;
    static final String FAVORITES = "favorites";
    private static final String DECKS = "decks";
    private static final String CUSTOM_WORDS = "custom_words";
    private final SharedPreferences preferences;
    private static final String IMPORTED_CSV = "imported_csv";
    private static final int MAX_SAVED_CSV_CHARS = 1_000_000;
    private static final String LAST_WORDS = "last_flash_words";
    private static final String PRACTICE_WORDS = "practice_words";
    private static final String LAST_INDEX = "last_flash_index";
    private static final Object IMPORT_LOCK = new Object();
    private final List<Word> sampleWords;
    volatile List<Word> words;

    VocabularyStore(Context context) {
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) {
            throw new IllegalStateException("Login required");
        }
        preferences = context.getSharedPreferences("vocabulary_part_ii_" + uid, Context.MODE_PRIVATE);
        sampleWords = readWords(context);
        words = combinedWords(readImported());
    }

    static List<Word> readWords(Context context) {
        LearningCatalog catalog = CatalogRepository.current();
        if (catalog != null) {
            List<Word> result = new ArrayList<>(catalog.words.size());
            catalog.words.forEach((id, item) -> result.add(new Word(id, catalog.topics.get(item.topicId),
                    item.word, item.meaning, item.ipa, item.partOfSpeech, item.exampleEn, item.exampleVi)));
            return result;
        }
        try (Reader reader = new InputStreamReader(
                context.getAssets().open("sample_topics.csv"), StandardCharsets.UTF_8)) {
            return VocabularyCsv.read(reader);
        } catch (IOException e) {
            Log.e("VocabularyStore", "Could not read sample_topics.csv", e);
            return Collections.emptyList();
        }
    }

    private List<Word> readImported() {
        String csv = preferences.getString(IMPORTED_CSV, null);
        if (csv == null) {
            return new ArrayList<>();
        }
        try {
            return VocabularyCsv.read(new StringReader(csv));
        } catch (IOException error) {
            Log.e("VocabularyStore", "Could not read imported CSV", error);
            return new ArrayList<>();
        }
    }

    private List<Word> combinedWords(List<Word> imported) {
        List<Word> combined = new ArrayList<>(sampleWords);
        combined.addAll(imported);
        return Collections.unmodifiableList(combined);
    }

    int importWords(List<Word> incoming, String deckName) throws IOException {
        synchronized (IMPORT_LOCK) {
            List<Word> imported = readImported();
            Map<String, Word> existing = new HashMap<>();
            for (Word word : combinedWords(imported)) {
                existing.put(word.english.toLowerCase(Locale.ROOT), word);
            }
            if (deckName != null && !readSet(DECKS).contains(deckName)) {
                throw new IOException("Bộ từ đã bị xóa. Hãy chọn một bộ khác.");
            }
            Set<String> deckWords = deckName == null ? new HashSet<>() : readSet(deckKey(deckName));
            int added = 0;
            for (Word word : incoming) {
                String normalized = word.english.toLowerCase(Locale.ROOT);
                Word knownWord = existing.get(normalized);
                if (knownWord == null) {
                    imported.add(word);
                    existing.put(normalized, word);
                }
                if (deckName == null ? knownWord == null
                        : deckWords.add((knownWord == null ? word : knownWord).id)) {
                    added++;
                }
            }
            if (sampleWords.size() + imported.size() + customWords().size() > VocabularyCsv.MAX_ROWS) {
                throw new IOException("Kho từ được tối đa " + VocabularyCsv.MAX_ROWS + " từ.");
            }
            if (added > 0) {
                StringWriter csv = new StringWriter();
                VocabularyCsv.write(csv, imported);
                String savedCsv = csv.toString();
                if (savedCsv.length() > MAX_SAVED_CSV_CHARS) {
                    throw new IOException("Dữ liệu đã nhập vượt dung lượng cho phép.");
                }
                SharedPreferences.Editor editor = preferences.edit().putString(IMPORTED_CSV, savedCsv);
                if (deckName != null) {
                    editor.putStringSet(deckKey(deckName), deckWords);
                }
                if (!editor.commit()) {
                    throw new IOException("Không ghi được dữ liệu CSV lên thiết bị.");
                }
            }
            words = combinedWords(imported);
            return added;
        }
    }

    void exportCsv(Writer writer, String deckName) throws IOException {
        List<Word> exportWords = deckName == null
                ? combinedWords(readImported()) : savedWords(deckKey(deckName));
        VocabularyCsv.write(writer, exportWords);
    }

    void scheduleReview(Word word, int days) {
        preferences.edit().putLong("due:" + word.id, today() + days).apply();
    }

    boolean hasStudied(Word word) {
        return preferences.contains("due:" + word.id);
    }

    List<Word> dueWords() {
        List<Word> result = new ArrayList<>();
        long currentDay = today();
        for (Word word : allWords()) {
            long dueDay = preferences.getLong("due:" + word.id, Long.MAX_VALUE);
            if (dueDay <= currentDay) {
                result.add(word);
            }
        }
        return result;
    }

    void startSession(List<Word> sessionWords, int index) {
        preferences.edit().putString(LAST_WORDS, encodeWordIds(sessionWords))
                .putInt(LAST_INDEX, index).apply();
    }

    void updateSessionPosition(int index) {
        preferences.edit().putInt(LAST_INDEX, index).apply();
    }

    int lastIndex() {
        return preferences.getInt(LAST_INDEX, 0);
    }

    private String encodeWordIds(List<Word> selection) {
        JSONArray ids = new JSONArray();
        for (Word word : selection) {
            ids.put(word.id);
        }
        return ids.toString();
    }

    void setPracticeWords(List<Word> selection) {
        preferences.edit().putString(PRACTICE_WORDS, encodeWordIds(selection)).apply();
    }

    List<Word> practiceWords() {
        return readWordIds(PRACTICE_WORDS);
    }

    List<Word> lastWords() {
        return readWordIds(LAST_WORDS);
    }

    private List<Word> readWordIds(String key) {
        List<Word> result = new ArrayList<>();
        Map<String, Word> known = new HashMap<>();
        for (Word word : allWords()) {
            known.put(word.id, word);
        }
        try {
            JSONArray ids = new JSONArray(preferences.getString(key, "[]"));
            for (int i = 0; i < ids.length(); i++) {
                Word match = known.get(ids.getString(i));
                if (match != null) {
                    result.add(match);
                }
            }
        } catch (JSONException error) {
            Log.e("VocabularyStore", "Could not read flashcard session", error);
        }
        return result;
    }

    private static long today() {
        Calendar local = Calendar.getInstance();
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        return utc.getTimeInMillis() / MILLIS_PER_DAY;
    }

    int dayIndex() {
        long today = today();
        long firstDay = preferences.getLong("first_day", today);
        if (!preferences.contains("first_day")) {
            preferences.edit().putLong("first_day", today).apply();
        }
        int days = Math.max(1, (words.size() + WORDS_PER_DAY - 1) / WORDS_PER_DAY);
        return (int) (Math.max(0L, today - firstDay) % days);
    }

    List<Word> dailyWords(int day) {
        List<Word> currentWords = words;
        int start = Math.min(day * WORDS_PER_DAY, currentWords.size());
        return currentWords.subList(start, Math.min(start + WORDS_PER_DAY, currentWords.size()));
    }

    List<String> decks() {
        List<String> names = new ArrayList<>(readSet(DECKS));
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    String deckDescription(String name) {
        return preferences.getString("description:" + name, "");
    }

    String deckFolder(String name) {
        return preferences.getString("folder:" + name, "");
    }

    boolean saveDeck(String oldName, String name, String description, String folder) {
        synchronized (IMPORT_LOCK) {
            Set<String> names = readSet(DECKS);
            if (name.isEmpty() || names.stream().anyMatch(existing ->
                    !existing.equals(oldName) && existing.equalsIgnoreCase(name))) {
                return false;
            }
            SharedPreferences.Editor editor = preferences.edit();
            if (oldName != null && !oldName.equals(name)) {
                if (!names.remove(oldName)) {
                    return false;
                }
                editor.putStringSet(deckKey(name), readSet(deckKey(oldName)))
                        .remove(deckKey(oldName)).remove("description:" + oldName)
                        .remove("folder:" + oldName);
            }
            names.add(name);
            editor.putStringSet(DECKS, names).putString("description:" + name, description)
                    .putString("folder:" + name, folder).apply();
            return true;
        }
    }

    void deleteDeck(String name) {
        synchronized (IMPORT_LOCK) {
            Set<String> names = readSet(DECKS);
            names.remove(name);
            String key = deckKey(name);
            Set<String> removed = readSet(key);
            SharedPreferences.Editor editor = preferences.edit().putStringSet(DECKS, names)
                    .remove(key).remove("description:" + name).remove("folder:" + name);
            removeOrphanWords(editor, removed, key);
            editor.apply();
        }
    }

    private List<Word> allWords() {
        List<Word> result = new ArrayList<>(words);
        result.addAll(customWords().values());
        return result;
    }

    private Map<String, Word> customWords() {
        Map<String, Word> custom = new LinkedHashMap<>();
        try {
            JSONArray saved = new JSONArray(preferences.getString(CUSTOM_WORDS, "[]"));
            for (int i = 0; i < saved.length(); i++) {
                JSONObject entry = saved.getJSONObject(i);
                String id = entry.getString("id");
                custom.put(id, new Word(id, "Từ cá nhân", entry.getString("word"),
                        entry.getString("meaning"), entry.optString("ipa"), "",
                        entry.optString("example_en"), entry.optString("example_vi")));
            }
        } catch (JSONException error) {
            Log.e("VocabularyStore", "Could not read personal words", error);
        }
        return custom;
    }

    private String encodeCustomWords(Map<String, Word> words) throws IOException {
        try {
            JSONArray entries = new JSONArray();
            for (Word word : words.values()) {
                entries.put(new JSONObject().put("id", word.id).put("word", word.english)
                        .put("meaning", word.meaning).put("ipa", word.ipa)
                        .put("example_en", word.exampleEn).put("example_vi", word.exampleVi));
            }
            return entries.toString();
        } catch (JSONException e) {
            throw new IOException("Không lưu được từ cá nhân.", e);
        }
    }

    void savePersonalWord(String key, Word existing, String english, String meaning, String ipa,
            String exampleEn, String exampleVi) throws IOException {
        synchronized (IMPORT_LOCK) {
            Map<String, Word> custom = customWords();
            String id = existing != null && custom.containsKey(existing.id)
                    ? existing.id : "@custom:" + UUID.randomUUID();
            if (!custom.containsKey(id) && words.size() + custom.size() >= VocabularyCsv.MAX_ROWS) {
                throw new IOException("Kho từ đã đầy.");
            }
            custom.put(id, new Word(id, "Từ cá nhân", english, meaning, ipa, "", exampleEn, exampleVi));
            Set<String> deck = readSet(key);
            if (existing != null) {
                deck.remove(existing.id);
            }
            deck.add(id);
            String json = encodeCustomWords(custom);
            if (json.length() > MAX_SAVED_CSV_CHARS) {
                throw new IOException("Từ cá nhân vượt dung lượng cho phép.");
            }
            preferences.edit().putString(CUSTOM_WORDS, json).putStringSet(key, deck).apply();
        }
    }

    private void removeOrphanWords(SharedPreferences.Editor editor, Set<String> removed, String oldDeckKey) {
        Map<String, Word> custom = customWords();
        Set<String> favorites = readSet(FAVORITES);
        Set<String> stillUsed = new HashSet<>();
        for (String name : decks()) {
            String key = deckKey(name);
            if (!key.equals(oldDeckKey)) {
                stillUsed.addAll(readSet(key));
            }
        }
        boolean changed = false;
        for (String id : removed) {
            if (!stillUsed.contains(id) && custom.remove(id) != null) {
                favorites.remove(id);
                editor.remove("due:" + id);
                changed = true;
            }
        }
        if (changed) {
            try {
                editor.putString(CUSTOM_WORDS, encodeCustomWords(custom)).putStringSet(FAVORITES, favorites);
            } catch (IOException error) {
                Log.e("VocabularyStore", "Could not remove personal words", error);
            }
        }
    }

    static String deckKey(String name) {
        return "deck:" + name;
    }

    private Set<String> readSet(String key) {
        return new HashSet<>(preferences.getStringSet(key, Collections.emptySet()));
    }

    List<Word> savedWords(String key) {
        Set<String> ids = readSet(key);
        List<Word> result = new ArrayList<>();
        for (Word word : allWords()) {
            if (ids.contains(word.id)) {
                result.add(word);
            }
        }
        return result;
    }

    boolean isSaved(String key, Word word) {
        return readSet(key).contains(word.id);
    }

    void setSaved(String key, Word word, boolean saved) {
        synchronized (IMPORT_LOCK) {
            Set<String> ids = readSet(key);
            SharedPreferences.Editor editor = preferences.edit();
            if (saved) {
                ids.add(word.id);
            } else {
                ids.remove(word.id);
                if (key.startsWith("deck:")) {
                    removeOrphanWords(editor, Collections.singleton(word.id), key);
                }
            }
            editor.putStringSet(key, ids).apply();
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

        private Word(String id, String topic, String english, String meaning, String ipa,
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
            text.append(meaning);
            if (!exampleEn.isEmpty()) {
                text.append("\n\n").append(exampleEn);
            }
            if (!exampleVi.isEmpty()) {
                text.append('\n').append(exampleVi);
            }
            return text.toString();
        }
    }
}
