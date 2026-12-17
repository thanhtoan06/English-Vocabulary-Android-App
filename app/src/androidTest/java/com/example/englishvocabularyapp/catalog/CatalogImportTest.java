package com.example.englishvocabularyapp.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class CatalogImportTest {
    private static final String ROW = "Học tập,read,đọc,riːd,v,\"Read, then repeat.\",Đọc rồi nhắc lại.";
    private static final String JSON = "{\"word\":\"read\",\"topic\":\"Học tập\",\"ipa\":\"riːd\","
            + "\"meaning\":\"đọc\",\"part_of_speech\":\"v\",\"example_en\":\"Read, then repeat.\","
            + "\"example_vi\":\"Đọc rồi nhắc lại.\"}";

    private LearningCatalog parse(String text, boolean json, LearningCatalog base) throws IOException {
        return CatalogImport.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)),
                json, base, false);
    }

    @Test
    public void seedRetainsOriginalWordIds() throws IOException {
        try (InputStream stream = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getAssets().open("sample_topics.csv")) {
            LearningCatalog seed = CatalogImport.parse(stream, false, new LearningCatalog(), true);
            assertEquals(100, seed.words.size());
            assertEquals(10, seed.topics.size());
            assertEquals("apple", seed.words.get("apple").word);
        }
    }

    @Test
    public void csvReusesTopicAndHandlesQuotesAndBom() throws IOException {
        LearningCatalog base = new LearningCatalog();
        String topic = base.putTopic(null, "HỌC TẬP");
        LearningCatalog result = parse("\uFEFF" + CatalogImport.HEADER + "\r\n" + ROW, false, base);
        LearningCatalog.Entry word = result.words.values().iterator().next();
        assertEquals(topic, word.topicId);
        assertEquals("Read, then repeat.", word.exampleEn);
        assertEquals("read doc", word.searchText);
        assertTrue(base.words.isEmpty());
    }

    @Test
    public void jsonHandlesFieldOrderAndMultipleTopics() throws IOException {
        LearningCatalog result = parse("[" + JSON + "," + JSON.replace("Học tập", "Sách") + "]",
                true, new LearningCatalog());
        assertEquals(2, result.words.size());
        assertEquals(2, result.topics.size());
    }

    @Test
    public void jsonKeepsMeaningsAndBilingualExamplesInOrder() throws IOException {
        String multi = "[" + JSON.replace("\"đọc\"", "[\"đọc\", \"hiểu\"]")
                .replace("\"Read, then repeat.\"", "[\"Read it.\", \"Read the map.\"]")
                .replace("\"Đọc rồi nhắc lại.\"", "[\"Đọc đi.\", \"Đọc bản đồ.\"]") + "]";
        LearningCatalog.Entry entry = parse(multi, true, new LearningCatalog())
                .words.values().iterator().next();
        assertEquals("đọc\nhiểu", WordContent.edit(entry.meaning));
        assertEquals("Read it.\nĐọc đi.\n\nRead the map.\nĐọc bản đồ.",
                WordContent.examples(entry.exampleEn, entry.exampleVi));
        reject(multi.replace(", \"Đọc bản đồ.\"", ""), true, new LearningCatalog());
        reject(multi.replace("\"hiểu\"", "null"), true, new LearningCatalog());
    }

    @Test
    public void invalidRowsAndDuplicatesNeverPartiallyChangeBase() throws IOException {
        LearningCatalog base = new LearningCatalog();
        String csv = CatalogImport.HEADER + "\n" + ROW + "\n";
        for (String input : new String[]{csv + ROW, csv + "x,y", csv + "\"broken",
                "word,topic\n" + ROW, csv + ROW.replace(",riːd,", ",,")}) {
            reject(input, false, base);
        }
        for (String input : new String[]{"[]", "[{}]", JSON, "[" + JSON + "] extra",
                "[" + JSON.replace("\"read\"", "12") + "]", "[" + JSON + "," + JSON + "]",
                "[" + JSON.replace("\"word\"", "\"word\":\"a\",\"word\"") + "]"}) {
            reject(input, true, base);
        }
        LearningCatalog existing = parse("[" + JSON + "]", true, base);
        reject(csv, false, existing);
        assertEquals(1, existing.words.size());
        assertTrue(base.topics.isEmpty());
        assertTrue(base.words.isEmpty());
    }

    @Test
    public void editsPreserveIdsAndDeleteOnlyTheSelectedTopic() throws IOException {
        LearningCatalog original = parse("[" + JSON + "]", true, new LearningCatalog());
        LearningCatalog copy = original.copy();
        String id = copy.words.keySet().iterator().next();
        String old = copy.words.get(id).topicId;
        String topic = copy.putTopic(null, "Viết");
        copy.putTopic(topic, "Luyện viết");
        copy.putWord(id, new LearningCatalog.Entry(topic, "write", "viết", "raɪt", "v",
                "Write a letter.", "Viết một lá thư."));
        copy.deleteTopic(old);
        assertEquals("write", copy.words.get(id).word);
        assertEquals("read", original.words.get(id).word);
        copy.deleteTopic(topic);
        assertTrue(copy.words.isEmpty());
    }

    private void reject(String text, boolean json, LearningCatalog base) {
        try {
            parse(text, json, base);
            fail("Expected an invalid file");
        } catch (IOException expected) {
            assertTrue(expected.getMessage() != null && !expected.getMessage().isEmpty());
        }
    }
}
