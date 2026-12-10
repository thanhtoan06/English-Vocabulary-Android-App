package com.example.englishvocabularyapp.ui.user;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;

final class VocabularyCsv {
    static final int MAX_ROWS = 5000;
    private static final int MAX_LINE_LENGTH = 4096;
    private static final String SHORT_HEADER = "topic,word,meaning";
    private static final String FULL_HEADER = SHORT_HEADER + ",ipa,part_of_speech,example_en,example_vi";

    private VocabularyCsv() {
    }

    static List<VocabularyStore.Word> read(Reader input) throws IOException {
        BufferedReader reader = new BufferedReader(input);
        String header = readLine(reader);
        String columns = header == null ? "" : header.replace("\uFEFF", "");
        boolean extended = FULL_HEADER.equals(columns);
        if (!extended && !SHORT_HEADER.equals(columns)) {
            throw new IOException("Dòng đầu phải theo mẫu 3 hoặc 7 cột của ứng dụng.");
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
            List<String> fields = readFields(line, lineNumber);
            if (fields.size() != (extended ? 7 : 3)
                    || fields.get(0).isEmpty() || fields.get(1).isEmpty() || fields.get(2).isEmpty()) {
                throw invalidRow(lineNumber);
            }
            words.add(new VocabularyStore.Word(fields.get(0), fields.get(1), fields.get(2),
                    extended ? fields.get(3) : "", extended ? fields.get(4) : "",
                    extended ? fields.get(5) : "", extended ? fields.get(6) : ""));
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

    private static List<String> readFields(String line, int lineNumber) throws IOException {
        List<String> fields = new ArrayList<>();
        int start = 0;
        while (start <= line.length()) {
            StringBuilder field = new StringBuilder();
            int end = start;
            if (start < line.length() && line.charAt(start) == '"') {
                end = readQuotedField(line, start + 1, field, lineNumber);
                if (end < line.length() && line.charAt(end) != ',') {
                    throw invalidRow(lineNumber);
                }
            } else {
                while (end < line.length() && line.charAt(end) != ',') {
                    char ch = line.charAt(end++);
                    if (ch == '"') {
                        throw invalidRow(lineNumber);
                    }
                    field.append(ch);
                }
            }
            fields.add(field.toString().trim());
            start = end + 1;
        }
        return fields;
    }

    private static int readQuotedField(String line, int start, StringBuilder field, int lineNumber)
            throws IOException {
        for (int i = start; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (i + 1 == line.length() || line.charAt(i + 1) != '"') {
                    return i + 1;
                }
                i++;
            }
            field.append(ch);
        }
        throw invalidRow(lineNumber);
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
            output.write(escape(word.partOfSpeech));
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
