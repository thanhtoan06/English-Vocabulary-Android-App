package com.example.englishvocabularyapp.catalog;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.JsonReader;
import android.util.JsonToken;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class CatalogImport {
    public static final String HEADER = "topic,word,meaning,ipa,part_of_speech,example_en,example_vi";
    private static final List<String> COLUMNS = Arrays.asList(HEADER.split(","));
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final int MAX_WORDS = 450;

    private CatalogImport() {
    }

    public static LearningCatalog read(ContentResolver resolver, Uri uri, LearningCatalog current)
            throws IOException {
        String name = null;
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                name = cursor.getString(0);
            }
        }
        String file = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (!file.endsWith(".csv") && !file.endsWith(".json")) {
            throw new IOException("Vui lòng chọn tệp .csv hoặc .json.");
        }
        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Không mở được tệp.");
            }
            return parse(input, file.endsWith(".json"), current, false);
        }
    }

    static LearningCatalog parse(InputStream input, boolean json, LearningCatalog current, boolean seed)
            throws IOException {
        String text = decode(input);
        LearningCatalog next = current.copy();
        if (json) {
            readJson(text, next);
        } else {
            readCsv(text, next, seed);
        }
        if (next.words.size() == current.words.size()) {
            throw new IOException("Tệp không chứa từ vựng.");
        }
        return next;
    }

    private static String decode(InputStream input) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (data.size() + count > MAX_BYTES) {
                throw new IOException("Tệp vượt quá 2 MB.");
            }
            data.write(buffer, 0, count);
        }
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(data.toByteArray())).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new IOException("Cần lưu tệp với bảng mã UTF-8.", e);
        }
    }

    private static void readCsv(String text, LearningCatalog next, boolean seed) throws IOException {
        BufferedReader reader = new BufferedReader(new StringReader(text));
        String header = reader.readLine();
        if (header == null || header.length() > 256 || !CsvFields.parse(header, 1).equals(COLUMNS)) {
            throw new IOException("Dòng 1 cần có đủ các cột theo thứ tự\n" + HEADER);
        }
        String line;
        int row = 1;
        int count = 0;
        while ((line = reader.readLine()) != null) {
            row++;
            if (line.trim().isEmpty()) {
                continue;
            }
            checkLimit(++count);
            if (line.length() > 4096) {
                throw new IOException("Dòng " + row + " quá dài.");
            }
            List<String> fields = CsvFields.parse(line, row);
            if (fields.size() != COLUMNS.size()) {
                throw new IOException("Dòng " + row + " phải có đúng 7 cột.");
            }
            append(next, fields.toArray(new String[0]), "Dòng " + row, seed);
        }
    }

    private static void readJson(String text, LearningCatalog next) throws IOException {
        int row = 0;
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            reader.setLenient(false);
            reader.beginArray();
            while (reader.hasNext()) {
                checkLimit(++row);
                String[] values = new String[COLUMNS.size()];
                reader.beginObject();
                while (reader.hasNext()) {
                    int index = COLUMNS.indexOf(reader.nextName());
                    if (index < 0 || values[index] != null) {
                        throw new IOException("Mục " + row + " có trường lạ hoặc trùng.");
                    }
                    if ((index == 2 || index == 5 || index == 6) && reader.peek() == JsonToken.BEGIN_ARRAY) {
                        StringBuilder lines = new StringBuilder();
                        reader.beginArray();
                        while (reader.hasNext()) {
                            if (reader.peek() != JsonToken.STRING) throw new IOException("Mục " + row + " cần chuỗi.");
                            String line = reader.nextString().trim();
                            if (line.isEmpty()) throw new IOException("Mục " + row + " có phần tử trống.");
                            if (lines.length() > 0) lines.append('\n');
                            lines.append(line);
                        }
                        reader.endArray();
                        values[index] = lines.toString();
                    } else {
                        if (reader.peek() != JsonToken.STRING) throw new IOException("Mục " + row + " cần chuỗi.");
                        values[index] = reader.nextString();
                    }
                }
                reader.endObject();
                if (Arrays.asList(values).contains(null)) {
                    throw new IOException("Mục " + row + " thiếu trường. Cần đủ\n" + HEADER);
                }
                append(next, values, "Mục " + row, false);
            }
            reader.endArray();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Có dữ liệu thừa sau mảng JSON.");
            }
        } catch (IllegalStateException | android.util.MalformedJsonException | java.io.EOFException e) {
            throw new IOException("JSON không đúng định dạng gần mục " + Math.max(1, row)
                    + ". Cần một mảng các đối tượng từ vựng.", e);
        }
    }

    private static void checkLimit(int count) throws IOException {
        if (count > MAX_WORDS) {
            throw new IOException("Hãy chia tệp thành các phần tối đa " + MAX_WORDS + " từ.");
        }
    }

    private static void append(LearningCatalog next, String[] values, String location, boolean seed)
            throws IOException {
        try {
            String topic = next.findOrAddTopic(values[0]);
            next.putWord(seed ? values[1] : null, new LearningCatalog.Entry(topic, values[1], values[2],
                    values[3], values[4], values[5], values[6]));
        } catch (IllegalArgumentException e) {
            throw new IOException(location + " · " + e.getMessage(), e);
        }
    }
}
