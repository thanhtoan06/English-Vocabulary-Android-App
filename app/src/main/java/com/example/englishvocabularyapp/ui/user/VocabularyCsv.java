package com.example.englishvocabularyapp.ui.user;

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
    private static final String SHORT_HEADER = "topic,word,meaning";
    private static final String FULL_HEADER = SHORT_HEADER + ",ipa,part_of_speech,example_en,example_vi";

    private VocabularyCsv() {
    }

    static List<VocabularyStore.Word> read(Reader input) throws IOException {
        return parse(input, false);
    }

    static List<VocabularyStore.Word> readLegacy(Reader input) throws IOException {
        return parse(input, true);
    }

    private static List<VocabularyStore.Word> parse(Reader input, boolean legacy) throws IOException {
        BufferedReader reader = new BufferedReader(input);
        String header = readLine(reader);
        String columns = header == null ? "" : header.replace("\uFEFF", "");
        boolean extended = FULL_HEADER.equals(columns);
        if (!extended && !(legacy && SHORT_HEADER.equals(columns))) {
            throw new IOException("CSV cần đủ 7 cột theo thứ tự\n" + FULL_HEADER);
        }
        List<VocabularyStore.Word> words = new ArrayList<>();
        String line;
        int lineNumber = 1;
        while ((line = readLine(reader)) != null) {
            lineNumber++;
            if (lineNumber > MAX_ROWS * 2 + 1) {
                throw new IOException("Tệp chứa quá nhiều dòng.");
            }
            if (line.trim().isEmpty()) {
                continue;
            }
            if (words.size() == MAX_ROWS) {
                throw new IOException("Mỗi tệp được tối đa " + MAX_ROWS + " từ.");
            }
            List<String> fields = CsvFields.parse(line, lineNumber);
            if (fields.size() != (extended ? 7 : 3)
                    || fields.get(0).isEmpty() || fields.get(1).isEmpty() || fields.get(2).isEmpty()) {
                throw invalidRow(lineNumber);
            }
            if (legacy) {
                words.add(new VocabularyStore.Word(fields.get(0), fields.get(1), fields.get(2),
                        extended ? fields.get(3) : "", extended ? fields.get(4) : "",
                        extended ? fields.get(5) : "", extended ? fields.get(6) : ""));
                continue;
            }
            if (fields.get(4).isEmpty()) {
                throw new IOException("Dòng " + lineNumber + " thiếu loại từ.");
            }
            for (String field : fields) {
                if (field.length() > 4096) throw new IOException("Dòng " + lineNumber + " có trường quá dài.");
            }
            try {
                String en = WordContent.encode(fields.get(5));
                String vi = WordContent.encode(fields.get(6));
                String meaning = WordContent.encode(fields.get(2));
                WordContent.validateExamples(en, vi);
                if (en.length() > 4096 || vi.length() > 4096 || meaning.length() > 4096) {
                    throw new IllegalArgumentException("Nội dung quá dài.");
                }
                words.add(new VocabularyStore.Word(fields.get(0), fields.get(1), meaning,
                        fields.get(3), "—".equals(fields.get(4)) ? "" : fields.get(4), en, vi));
            } catch (IllegalArgumentException error) {
                throw new IOException("Dòng " + lineNumber + " · " + error.getMessage(), error);
            }
        }
        return words;
    }

    private static String readLine(BufferedReader reader) throws IOException {
        StringBuilder line = new StringBuilder();
        int next;
        while ((next = reader.read()) != -1) {
            if (next == '\n') {
                break;
            }
            if (line.length() == MAX_LINE_LENGTH) {
                throw new IOException("Một dòng CSV dài quá " + MAX_LINE_LENGTH + " ký tự.");
            }
            line.append((char) next);
        }
        if (next == -1 && line.length() == 0) {
            return null;
        }
        return line.toString().replaceFirst("\\r$", "");
    }

    private static IOException invalidRow(int lineNumber) {
        return new IOException("Dòng " + lineNumber + " sai định dạng hoặc thiếu chủ đề, từ, nghĩa.");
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
