package com.example.englishvocabularyapp.ui.user;

import android.content.Context;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class NotificationInbox {
    static final String TYPE_DUE = "due";
    static final String TYPE_GOAL = "goal";
    static final String TYPE_WOTD = "wotd";
    static final String TYPE_TOPIC = "topic";

    private static final String CATALOG_KEY = "catalog_inbox";
    private static final int MAX_ITEMS = 60;

    static final class Item {
        final String id;
        final String type;
        final String title;
        final String message;
        final long timestamp;
        final boolean read;

        Item(String id, String type, String title, String message, long timestamp, boolean read) {
            this.id = id;
            this.type = type;
            this.title = title;
            this.message = message;
            this.timestamp = timestamp;
            this.read = read;
        }
    }

    private NotificationInbox() {}

    private static Map<String, Object> toRow(Item item, boolean deleted) {
        return LearningData.fields(
                "id", item.id,
                "type", item.type,
                "title", item.title,
                "message", item.message,
                "timestamp", item.timestamp,
                "read", item.read,
                "deleted", deleted
        );
    }

    private static Item fromRow(Map<String, Object> row) {
        if (row == null) return null;
        Object idObj = row.get("id");
        String id = idObj instanceof String ? (String) idObj : "";
        if (id.isEmpty()) return null;
        Object typeObj = row.get("type");
        Object titleObj = row.get("title");
        Object msgObj = row.get("message");
        Object timeObj = row.get("timestamp");
        Object readObj = row.get("read");
        return new Item(
                id,
                typeObj instanceof String ? (String) typeObj : TYPE_WOTD,
                titleObj instanceof String ? (String) titleObj : "",
                msgObj instanceof String ? (String) msgObj : "",
                timeObj instanceof Number ? ((Number) timeObj).longValue() : System.currentTimeMillis(),
                Boolean.TRUE.equals(readObj)
        );
    }

    private static LearningData dataFor(Context context, String uid) {
        if (uid == null || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) return null;
        return LearningData.get(context);
    }

    private static List<Item> activeItems(LearningData data) {
        List<Item> result = new ArrayList<>();
        for (Map<String, Object> row : data.list(LearningData.NOTIFICATIONS)) {
            if (Boolean.TRUE.equals(row.get("deleted"))) continue;
            Item item = fromRow(row);
            if (item == null || "leech".equals(item.type)) continue;
            result.add(item);
        }
        Collections.sort(result, (a, b) -> Long.compare(b.timestamp, a.timestamp));
        return result;
    }

    static List<Item> list(Context context, String uid) {
        LearningData data = dataFor(context, uid);
        if (data == null) return new ArrayList<>();
        return activeItems(data);
    }

    static int unreadCount(Context context, String uid) {
        if (uid == null) return 0;
        int count = 0;
        for (Item item : list(context, uid)) {
            if (!item.read) count++;
        }
        return count;
    }

    private static void trimOverflow(LearningData data, Map<String, Map<String, Object>> changes) {
        List<Item> items = activeItems(data);
        if (items.size() <= MAX_ITEMS) return;
        for (int i = MAX_ITEMS; i < items.size(); i++) {
            Item item = items.get(i);
            String key = LearningData.key(LearningData.NOTIFICATIONS, item.id);
            changes.put(key, null);
        }
    }

    private static Item putUpsert(LearningData data, Map<String, Map<String, Object>> changes,
                                  String id, String type, String title, String message,
                                  boolean updateIfExists) {
        if (id == null || id.isEmpty()) return null;
        String key = LearningData.key(LearningData.NOTIFICATIONS, id);
        Map<String, Object> existingRow = data.get(key);
        if (existingRow != null) {
            if (Boolean.TRUE.equals(existingRow.get("deleted"))) return null;
            Item existing = fromRow(existingRow);
            if (existing != null) {
                if (updateIfExists && (!existing.title.equals(title) || !existing.message.equals(message))) {
                    changes.put(key, toRow(new Item(id, type, title, message, existing.timestamp, existing.read), false));
                }
                return null;
            }
        }
        Item created = new Item(id, type, title, message, System.currentTimeMillis(), false);
        changes.put(key, toRow(created, false));
        return created;
    }

    private static Set<String> stringSet(Object value) {
        Set<String> out = new HashSet<>();
        if (value instanceof List) {
            for (Object entry : (List<?>) value) {
                if (entry instanceof String) out.add((String) entry);
            }
        }
        return out;
    }

    static synchronized void trackCatalog(Context context, String uid) {
        LearningCatalog catalog = CatalogRepository.current();
        LearningData data = dataFor(context, uid);
        if (catalog == null || data == null || !data.isSynced(LearningData.PREFERENCES)) return;
        String prefKey = LearningData.key(LearningData.PREFERENCES, CATALOG_KEY);
        Map<String, Object> current = data.get(prefKey);
        if (current == null) {
            data.put(prefKey, LearningData.fields(
                    "seen", new ArrayList<>(catalog.topics.keySet()),
                    "new", new ArrayList<>(),
                    "seenWords", new ArrayList<>(catalog.words.keySet()),
                    "newWords", new ArrayList<>()
            ));
            return;
        }
        Set<String> seen = stringSet(current.get("seen"));
        Set<String> news = stringSet(current.get("new"));
        Set<String> seenWords = current.containsKey("seenWords")
                ? stringSet(current.get("seenWords"))
                : new HashSet<>(catalog.words.keySet());
        Set<String> newsWords = stringSet(current.get("newWords"));
        boolean changed = !current.containsKey("seenWords");
        for (String id : catalog.topics.keySet()) {
            if (seen.add(id)) {
                news.add(id);
                changed = true;
            }
        }
        for (String id : catalog.words.keySet()) {
            if (seenWords.add(id)) {
                newsWords.add(id);
                changed = true;
            }
        }
        if (changed) {
            data.put(prefKey, LearningData.fields(
                    "seen", new ArrayList<>(seen),
                    "new", new ArrayList<>(news),
                    "seenWords", new ArrayList<>(seenWords),
                    "newWords", new ArrayList<>(newsWords)
            ));
        }
    }

    static synchronized boolean addGoalCompleted(Context context, String uid, int streakDays) {
        LearningData data = dataFor(context, uid);
        if (data == null || !data.isSynced(LearningData.NOTIFICATIONS)) return false;
        String today = StudyClock.date(System.currentTimeMillis());
        String id = "goal:" + today;
        String msg = context.getString(R.string.notification_goal_message, Math.max(1, streakDays));
        Map<String, Map<String, Object>> changes = new HashMap<>();
        Item created = putUpsert(data, changes, id, TYPE_GOAL,
                context.getString(R.string.notification_goal_title), msg, true);
        if (!changes.isEmpty()) data.write(changes);
        if (created != null) SystemNotifier.notifyItem(context, created);
        return true;
    }

    static synchronized void syncDaily(Context context, String uid, VocabularyStore store) {
        LearningData data = dataFor(context, uid);
        if (data == null || store == null || !data.isSynced(LearningData.NOTIFICATIONS)) return;
        String today = StudyClock.date(System.currentTimeMillis());
        Map<String, Map<String, Object>> changes = new HashMap<>();
        List<Item> newlyCreated = new ArrayList<>();

        String dueId = "due:" + today;
        String dueKey = LearningData.key(LearningData.NOTIFICATIONS, dueId);
        List<VocabularyStore.Word> due = store.dueWords();
        if (!due.isEmpty()) {
            int overdue = 0;
            for (VocabularyStore.Word word : due) {
                if (store.overdueDays(word) > 0) overdue++;
            }
            String msg = overdue > 0
                    ? context.getString(R.string.notification_due_overdue_message, due.size(), overdue)
                    : context.getString(R.string.notification_due_message, due.size());
            Item created = putUpsert(data, changes, dueId, TYPE_DUE,
                    context.getString(R.string.notification_due_title), msg, true);
            if (created != null) newlyCreated.add(created);
        } else {
            Map<String, Object> existing = data.get(dueKey);
            if (existing != null && !Boolean.TRUE.equals(existing.get("deleted"))) {
                changes.put(dueKey, null);
            }
        }

        if (!store.dailyWords(store.dayIndex()).isEmpty()) {
            Item created = putUpsert(data, changes, "wotd:" + today, TYPE_WOTD,
                    context.getString(R.string.notification_wotd_title),
                    context.getString(R.string.notification_wotd_message),
                    false);
            if (created != null) newlyCreated.add(created);
        }

        LearningCatalog catalog = CatalogRepository.current();
        if (catalog != null) {
            String prefKey = LearningData.key(LearningData.PREFERENCES, CATALOG_KEY);
            Map<String, Object> current = data.get(prefKey);
            if (current != null) {
                Set<String> seen = stringSet(current.get("seen"));
                Set<String> news = stringSet(current.get("new"));
                Set<String> seenWords = stringSet(current.get("seenWords"));
                Set<String> newsWords = stringSet(current.get("newWords"));
                Set<String> newTopicIds = new HashSet<>(news);
                if (!news.isEmpty()) {
                    boolean consumedAny = false;
                    for (Map.Entry<String, String> topic : catalog.topics.entrySet()) {
                        String topicId = topic.getKey();
                        if (news.contains(topicId)) {
                            Item created = putUpsert(data, changes, "topic:" + topicId, TYPE_TOPIC,
                                    context.getString(R.string.notification_new_topic_title, topic.getValue()),
                                    context.getString(R.string.notification_new_topic_message),
                                    false);
                            if (created != null) newlyCreated.add(created);
                            news.remove(topicId);
                            consumedAny = true;
                        }
                    }
                    if (consumedAny) {
                        changes.put(prefKey, LearningData.fields(
                                "seen", new ArrayList<>(seen),
                                "new", new ArrayList<>(news),
                                "seenWords", new ArrayList<>(seenWords),
                                "newWords", new ArrayList<>(newsWords)
                        ));
                    }
                }
                if (!newsWords.isEmpty()) {
                    Map<String, Integer> newWordCounts = new HashMap<>();
                    for (String wordId : newsWords) {
                        LearningCatalog.Entry entry = catalog.words.get(wordId);
                        if (entry == null) continue;
                        if (newTopicIds.contains(entry.topicId)) continue;
                        newWordCounts.put(entry.topicId,
                                newWordCounts.getOrDefault(entry.topicId, 0) + 1);
                    }
                    boolean consumedAny = false;
                    for (Map.Entry<String, Integer> countEntry : newWordCounts.entrySet()) {
                        String topicId = countEntry.getKey();
                        String topicName = catalog.topics.getOrDefault(topicId,
                                context.getString(R.string.notification_topic_fallback));
                        int count = countEntry.getValue();
                        Item created = putUpsert(data, changes,
                                "topic-update:" + topicId, TYPE_TOPIC,
                                context.getString(R.string.notification_updated_topic_title, topicName),
                                context.getString(R.string.notification_updated_topic_message, count),
                                false);
                        if (created != null) newlyCreated.add(created);
                        consumedAny = true;
                    }
                    if (consumedAny) {
                        for (String wordId : newsWords) {
                            LearningCatalog.Entry entry = catalog.words.get(wordId);
                            if (entry != null && !newTopicIds.contains(entry.topicId)) {
                                seenWords.add(wordId);
                            }
                        }
                        newsWords.clear();
                        changes.put(prefKey, LearningData.fields(
                                "seen", new ArrayList<>(seen),
                                "new", new ArrayList<>(news),
                                "seenWords", new ArrayList<>(seenWords),
                                "newWords", new ArrayList<>(newsWords)
                        ));
                    }
                }
            }
        }

        if (!changes.isEmpty()) {
            data.write(changes);
            Map<String, Map<String, Object>> trim = new HashMap<>();
            trimOverflow(data, trim);
            if (!trim.isEmpty()) data.write(trim);
        }
        for (Item item : newlyCreated) {
            SystemNotifier.notifyItem(context, item);
        }
    }

    static synchronized void markRead(Context context, String uid, String id, boolean read) {
        LearningData data = dataFor(context, uid);
        if (data == null || id == null) return;
        String key = LearningData.key(LearningData.NOTIFICATIONS, id);
        Map<String, Object> row = data.get(key);
        if (row == null || Boolean.TRUE.equals(row.get("deleted"))) return;
        Item item = fromRow(row);
        if (item == null || item.read == read) return;
        data.put(key, toRow(new Item(item.id, item.type, item.title, item.message, item.timestamp, read), false));
    }

    static synchronized void markAllRead(Context context, String uid) {
        LearningData data = dataFor(context, uid);
        if (data == null) return;
        Map<String, Map<String, Object>> changes = new HashMap<>();
        for (Item item : activeItems(data)) {
            if (!item.read) {
                changes.put(LearningData.key(LearningData.NOTIFICATIONS, item.id),
                        toRow(new Item(item.id, item.type, item.title, item.message, item.timestamp, true), false));
            }
        }
        if (!changes.isEmpty()) data.write(changes);
    }

    static synchronized void delete(Context context, String uid, String id) {
        LearningData data = dataFor(context, uid);
        if (data == null || id == null) return;
        String key = LearningData.key(LearningData.NOTIFICATIONS, id);
        data.put(key, LearningData.fields("id", id, "deleted", true,
                "timestamp", System.currentTimeMillis()));
    }

    static synchronized void deleteAll(Context context, String uid) {
        LearningData data = dataFor(context, uid);
        if (data == null) return;
        Map<String, Map<String, Object>> changes = new HashMap<>();
        long now = System.currentTimeMillis();
        for (Item item : activeItems(data)) {
            changes.put(LearningData.key(LearningData.NOTIFICATIONS, item.id),
                    LearningData.fields("id", item.id, "deleted", true, "timestamp", now));
        }
        if (!changes.isEmpty()) data.write(changes);
    }

    static String formatTime(Context context, long timestamp) {
        long diff = Math.max(0L, System.currentTimeMillis() - timestamp);
        if (diff < 60_000L) return context.getString(R.string.notification_time_just_now);
        if (diff < 3_600_000L) {
            return context.getString(R.string.notification_time_minutes_ago, diff / 60_000L);
        }
        if (diff < 86_400_000L && StudyClock.dayOf(timestamp) == StudyClock.today()) {
            String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(timestamp));
            return context.getString(R.string.notification_time_today, time);
        }
        return new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault()).format(new Date(timestamp));
    }
}
