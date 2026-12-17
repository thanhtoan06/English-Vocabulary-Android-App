package com.example.englishvocabularyapp.ui.user;

import static com.example.englishvocabularyapp.ui.user.LearningData.DECKS;
import static com.example.englishvocabularyapp.ui.user.LearningData.PROGRESS;
import static com.example.englishvocabularyapp.ui.user.LearningData.SAVED;
import static com.example.englishvocabularyapp.ui.user.LearningData.WORDS;
import static com.example.englishvocabularyapp.ui.user.LearningData.fields;
import static com.example.englishvocabularyapp.ui.user.LearningData.key;
import static com.example.englishvocabularyapp.ui.user.VocabularyStore.ORIGIN;
import static com.example.englishvocabularyapp.ui.user.VocabularyStore.RECENT;
import static com.example.englishvocabularyapp.ui.user.VocabularyStore.SELECTED;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class VocabularyMigration {
    private VocabularyMigration() {
    }

    static Map<String, Map<String, Object>> migrate(SharedPreferences old)
            throws JSONException, IOException {
        Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
        Map<String, String> aliases = new HashMap<>();
        String csv = old.getString("imported_csv", null);
        if (csv != null) {
            for (VocabularyStore.Word item : VocabularyCsv.readLegacy(new StringReader(csv))) {
                VocabularyStore.Word value = VocabularyStore.imported(item);
                aliases.put(item.id, value.id);
                changes.put(key(WORDS, value.id), VocabularyStore.encode(value, "csv"));
            }
        }
        JSONArray custom = new JSONArray(old.getString("custom_words", "[]"));
        for (int i = 0; i < custom.length(); i++) {
            JSONObject row = custom.getJSONObject(i);
            VocabularyStore.Word value = new VocabularyStore.Word(row.getString("id"), "Từ cá nhân",
                    row.getString("word"), row.getString("meaning"), row.optString("ipa"),
                    row.optString("part_of_speech"), row.optString("example_en"),
                    row.optString("example_vi"));
            changes.put(key(WORDS, value.id), VocabularyStore.encode(value, "manual"));
        }
        for (String name : old.getStringSet("decks", Collections.emptySet())) {
            List<String> members = new ArrayList<>();
            for (String id : old.getStringSet("deck:" + name, Collections.emptySet())) {
                members.add(aliases.getOrDefault(id, id));
            }
            changes.put(VocabularyStore.deckKey(name), fields("name", name,
                    "description", old.getString("description:" + name, ""),
                    "folder", old.getString("folder:" + name, ""), "wordIds", members));
        }
        for (String id : old.getStringSet(VocabularyStore.FAVORITES, Collections.emptySet())) {
            String wordId = aliases.getOrDefault(id, id);
            changes.put(key(SAVED, wordId), fields("wordId", wordId));
        }
        for (String pref : old.getAll().keySet()) {
            if (pref.startsWith("due:")) {
                String id = pref.substring(4);
                String wordId = aliases.getOrDefault(id, id);
                changes.put(key(PROGRESS, wordId), fields("wordId", wordId,
                        "dueDay", old.getLong(pref, 0), "rating", 0L, "status", "learning"));
            }
        }
        for (String pref : new String[]{"last_flash_words", "practice_words"}) {
            if (!old.contains(pref)) continue;
            JSONArray array = new JSONArray(old.getString(pref, "[]"));
            List<String> selection = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                String id = array.getString(i);
                selection.add(aliases.getOrDefault(id, id));
            }
            boolean flash = "last_flash_words".equals(pref);
            changes.put(flash ? RECENT : SELECTED, fields("wordIds", selection,
                    "index", flash ? (long) old.getInt("last_flash_index", 0) : 0L));
        }
        if (old.contains("first_day")) {
            changes.put(ORIGIN, fields("firstDay", old.getLong("first_day", 0)));
        }
        return changes;
    }
}
