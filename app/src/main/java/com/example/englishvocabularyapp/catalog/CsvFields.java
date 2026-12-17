package com.example.englishvocabularyapp.catalog;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class CsvFields {
    private CsvFields() {
    }

    public static List<String> parse(String line, int lineNumber) throws IOException {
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
        return new IOException("Dòng " + lineNumber + " có dấu ngoặc kép không hợp lệ.");
    }
}
