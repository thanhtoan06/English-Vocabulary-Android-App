package com.example.englishvocabularyapp.ui.user;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;

public class LearningMigrationTest {
    @Test
    public void migratedCsvKeepsDeckFavoriteReviewAndSessionReferences() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "test_learning_" + UUID.randomUUID();
        SharedPreferences original = context.getSharedPreferences(name, Context.MODE_PRIVATE);
        try {
            original.edit()
                    .putString("imported_csv", "topic,word,meaning\nĐọc,book,sách\n")
                    .putStringSet("favorites", Collections.singleton("book"))
                    .putStringSet("decks", Collections.singleton("Bộ từ"))
                    .putStringSet("deck:Bộ từ", Collections.singleton("book"))
                    .putString("folder:Bộ từ", "Ôn tập")
                    .putLong("due:book", 21000L)
                    .putString("last_flash_words", "[\"book\"]")
                    .putInt("last_flash_index", 0)
                    .apply();
            Map<String, Map<String, Object>> records = VocabularyMigration.migrate(original);
            Map<String, Object> deck = records.get(VocabularyStore.deckKey("Bộ từ"));
            assertNotNull(deck);
            assertEquals("Ôn tập", deck.get("folder"));
            Map<String, Object> session = records.get("study_sessions/flashcard");
            assertNotNull(session);
            assertEquals(deck.get("wordIds"), session.get("wordIds"));
            Object ids = deck.get("wordIds");
            assertTrue(ids instanceof java.util.List);
            String id = (String) ((java.util.List<?>) ids).get(0);
            assertTrue(id.startsWith("@csv:"));
            assertEquals(id, records.get(LearningData.key("favorites", id)).get("wordId"));
            assertEquals(21000L, records.get(LearningData.key("word_progress", id)).get("dueDay"));
            assertEquals("sách", records.get(LearningData.key("personal_words", id)).get("meaning"));
            assertEquals(records, VocabularyMigration.migrate(original));
            assertTrue(original.contains("due:book"));
        } finally {
            context.deleteSharedPreferences(name);
        }
    }
}
