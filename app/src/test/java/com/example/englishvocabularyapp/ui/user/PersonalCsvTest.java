package com.example.englishvocabularyapp.ui.user;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PersonalCsvTest {
    private static final String HEADER = "topic,word,meaning,ipa,part_of_speech,example_en,example_vi\n";

    @Test
    public void shortHeaderIsOnlyAcceptedDuringMigration() throws IOException {
        String old = "topic,word,meaning\nTài chính,bank,ngân hàng\n";
        reject(old);
        assertEquals(1, VocabularyCsv.readLegacy(new StringReader(old)).size());
    }

    @Test
    public void rejectsMissingPartOfSpeechAndUnpairedExamples() {
        for (String row : new String[]{"Sách,read,đọc,,,,", "Sách,read,đọc,,v,Read.,",
                "Sách,read,đọc,,v,Read. || Read it.,Đọc.", "Sách,read,đọc || ,,v,,",
                "Sách,read,đọc,,v,", "Sách,,đọc,,v,,"}) {
            reject(HEADER + row);
        }
    }

    @Test
    public void preservesMeaningsExamplesAndQuotedCommasAcrossExport() throws IOException {
        String row = "Sách,read,đọc || hiểu,,v,\"Read, please. || Read this.\",Đọc đi. || Đọc cái này.";
        List<Word> words = VocabularyCsv.read(new StringReader("\uFEFF" + HEADER + row + "\r\n"));
        StringWriter output = new StringWriter();
        VocabularyCsv.write(output, words);
        Word result = VocabularyCsv.read(new StringReader(output.toString())).get(0);
        assertEquals("v", result.partOfSpeech);
        assertEquals("", result.ipa);
        assertEquals("đọc\nhiểu", WordContent.edit(result.meaning));
        assertEquals("Read, please.\nĐọc đi.\n\nRead this.\nĐọc cái này.",
                WordContent.examples(result.exampleEn, result.exampleVi));
    }

    @Test
    public void detectsDuplicatesWithoutCollapsingDifferentSensesPartsOrTopics() throws IOException {
        List<Word> words = VocabularyCsv.read(new StringReader(HEADER
                + "Sách,book,sách,,n,,\n"
                + "SÁCH,BOOK,sa\u0301ch,bʊk,N,,\n"
                + "Sách,book,quyển,,n,,\n"
                + "Sách,book,sách,,v,,\n"
                + "Trường,book,sách,,n,,\n"));
        Set<String> identities = new HashSet<>();
        for (Word word : words) identities.add(VocabularyStore.identity(word));
        assertEquals(4, identities.size());
    }

    private void reject(String csv) {
        try {
            VocabularyCsv.read(new StringReader(csv));
            fail("Accepted malformed CSV");
        } catch (IOException expected) {
            assertTrue(expected.getMessage() != null && !expected.getMessage().isEmpty());
        }
    }
}
