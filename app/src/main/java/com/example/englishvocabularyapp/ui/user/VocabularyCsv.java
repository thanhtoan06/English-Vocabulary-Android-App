package com.example.englishvocabularyapp.ui.user;

import android.content.Context;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CsvFields;
import com.example.englishvocabularyapp.catalog.WordContent;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;

final class VocabularyCsv {
    static final int MAX_ROWS = 5000;
    private static final int MAX_LINE_LENGTH = 16384;
    private static final String FULL_HEADER = "topic,word,meaning,ipa,part_of_speech,example_en,example_vi";

    private VocabularyCsv() {
    }

    static List<VocabularyStore.Word> read(Context context, Reader input) throws IOException {
        BufferedReader reader = new BufferedReader(input);
        String header = readLine(context, reader);
        String columns = header == null ? "" : header.replace("\uFEFF", "");
        if (!FULL_HEADER.equals(columns)) {
            throw new IOException(context.getString(R.string.vocabulary_csv_header_error, FULL_HEADER));
        }
        List<VocabularyStore.Word> words = new ArrayList<>();
        String line;
        int lineNumber = 1;
        while ((line = readLine(context, reader)) != null) {
            lineNumber++;
            if (lineNumber > MAX_ROWS * 2 + 1) {
                throw new IOException(context.getString(R.string.vocabulary_csv_too_many_lines));
            }
            if (line.trim().isEmpty()) {
                continue;
            }
            if (words.size() == MAX_ROWS) {
                throw new IOException(context.getString(R.string.vocabulary_csv_max_rows, MAX_ROWS));
            }
            List<String> fields = CsvFields.parse(line, lineNumber);
            if (fields.size() != 7
                    || fields.get(0).isEmpty() || fields.get(1).isEmpty() || fields.get(2).isEmpty()) {
                throw invalidRow(context, lineNumber);
            }
            if (fields.get(4).isEmpty()) {
                throw new IOException(context.getString(
                        R.string.vocabulary_csv_missing_part_of_speech, lineNumber));
            }
            for (String field : fields) {
                if (field.length() > 4096) {
                    throw new IOException(context.getString(R.string.vocabulary_csv_field_too_long, lineNumber));
                }
            }
            try {
                String en = WordContent.encode(fields.get(5));
                String vi = WordContent.encode(fields.get(6));
                String meaning = WordContent.encode(fields.get(2));
                WordContent.validateExamples(en, vi);
                if (en.length() > 4096 || vi.length() > 4096 || meaning.length() > 4096) {
                    throw new IllegalArgumentException(context.getString(R.string.vocabulary_csv_content_too_long));
                }
                words.add(new VocabularyStore.Word(fields.get(0), fields.get(1), meaning,
                        fields.get(3), "—".equals(fields.get(4)) ? "" : fields.get(4), en, vi));
            } catch (IllegalArgumentException error) {
                throw new IOException(context.getString(
                        R.string.vocabulary_csv_line_error, lineNumber, error.getMessage()), error);
            }
        }
        return words;
    }

    private static String readLine(Context context, BufferedReader reader) throws IOException {
        StringBuilder line = new StringBuilder();
        int next;
        while ((next = reader.read()) != -1) {
            if (next == '\n') {
                break;
            }
            if (line.length() == MAX_LINE_LENGTH) {
                throw new IOException(context.getString(R.string.vocabulary_csv_line_limit, MAX_LINE_LENGTH));
            }
            line.append((char) next);
        }
        if (next == -1 && line.length() == 0) {
            return null;
        }
        return line.toString().replaceFirst("\\r$", "");
    }

    private static IOException invalidRow(Context context, int lineNumber) {
        return new IOException(context.getString(R.string.vocabulary_csv_invalid_row, lineNumber));
    }

    static void write(Writer output, List<VocabularyStore.Word> words) throws IOException {
        output.write(FULL_HEADER);
        output.write('\n');
        for (VocabularyStore.Word word : words) {
            output.write(escape(word.topic));
            output.write(',');
            output.write(escape(word.english));
            output.write(',');
            output.write(escape(word.meaning));
            output.write(',');
            output.write(escape(word.ipa));
            output.write(',');
            output.write(escape(word.partOfSpeech.isEmpty() ? "—" : word.partOfSpeech));
            output.write(',');
            output.write(escape(word.exampleEn));
            output.write(',');
            output.write(escape(word.exampleVi));
            output.write('\n');
        }
    }

    private static String escape(String value) {
        if (!value.contains(",") && !value.contains("\"")) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
