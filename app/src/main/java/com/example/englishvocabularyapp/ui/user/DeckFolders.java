package com.example.englishvocabularyapp.ui.user;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

final class DeckFolders {
    private final LearningData data;

    DeckFolders(LearningData data) {
        this.data = data;
    }

    private static String path(String name) {
        return LearningData.key(LearningData.FOLDERS, name.toLowerCase(Locale.ROOT));
    }

    List<String> names() {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Map<String, Object> folder : data.list(LearningData.FOLDERS)) {
            names.add((String) folder.get("name"));
        }
        for (Map<String, Object> deck : data.list(LearningData.DECKS)) {
            String folder = (String) deck.get("folder");
            if (folder != null && !folder.isEmpty()) names.add(folder);
        }
        return new ArrayList<>(names);
    }

    List<String> decks(String folder) {
        List<String> names = new ArrayList<>();
        for (Map<String, Object> row : data.list(LearningData.DECKS)) {
            if (folder.equalsIgnoreCase((String) row.get("folder"))) names.add((String) row.get("name"));
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    String resolve(String name, Map<String, Map<String, Object>> changes) {
        if (name.isEmpty()) return "";
        for (String existing : names()) {
            if (existing.equalsIgnoreCase(name)) {
                name = existing;
                break;
            }
        }
        if (data.get(path(name)) == null) {
            changes.put(path(name), LearningData.fields("name", name));
        }
        return name;
    }

    void save(String oldName, String newName) {
        synchronized (data) {
            if (newName != null) {
                if (newName.isEmpty() || newName.length() > 100) {
                    throw new IllegalArgumentException("Nhập tên thư mục từ 1 đến 100 ký tự.");
                }
                for (String folder : names()) {
                    if (folder.equalsIgnoreCase(newName) && !folder.equalsIgnoreCase(oldName)) {
                        throw new IllegalArgumentException("Tên thư mục đã tồn tại.");
                    }
                }
            }
            Map<String, Map<String, Object>> changes = new LinkedHashMap<>();
            if (oldName != null) {
                changes.put(path(oldName), null);
                for (String deck : decks(oldName)) {
                    String key = VocabularyStore.deckKey(deck);
                    Map<String, Object> row = new HashMap<>(data.get(key));
                    row.put("folder", newName == null ? "" : newName);
                    changes.put(key, row);
                }
            }
            if (newName != null) changes.put(path(newName), LearningData.fields("name", newName));
            data.write(changes);
        }
    }
}
