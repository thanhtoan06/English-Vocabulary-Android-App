package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public final class LearningData {
    static final String WORDS = "personal_words";
    static final String DECKS = "personal_decks";
    static final String FOLDERS = "personal_folders";
    static final String SAVED = "favorites";
    static final String PROGRESS = "word_progress";
    static final String SESSIONS = "study_sessions";
    static final String LEECH = "leech_words";
    static final String PRACTICE = "practice_results";
    static final String EXAMS = "exam_history";
    static final String NOTIFICATIONS = "notifications";
    static final String PREFERENCES = "user_preferences";
    private static final List<String> GROUPS = Arrays.asList(WORDS, DECKS, FOLDERS, SAVED, PROGRESS, SESSIONS,
            LEECH, PRACTICE, EXAMS, NOTIFICATIONS, PREFERENCES);
    private static final Executor WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String PENDING = "pending";
    private static LearningData active;

    private final Map<String, Map<String, Object>> rows = new LinkedHashMap<>();
    private final Map<String, Long> pending = new LinkedHashMap<>();
    private final Set<String> legacy = new HashSet<>();
    private final Set<String> syncedGroups = new HashSet<>();
    private final List<ListenerRegistration> subscriptions = new ArrayList<>();
    private final Set<Runnable> callbacks = new HashSet<>();
    private final SharedPreferences cache;
    private final FirebaseManager firebase = FirebaseManager.getInstance();
    private final DocumentReference profile;
    final String uid;
    private long sequence;
    private boolean uploading;
    private boolean stopped;
    private final Runnable upload = () -> WORKER.execute(this::flush);
    private final Runnable notifyViews = () -> {
        List<Runnable> listeners;
        synchronized (this) {
            listeners = new ArrayList<>(callbacks);
        }
        for (Runnable listener : listeners) listener.run();
    };

    public static synchronized LearningData get(Context context) {
        if (context == null) return null;
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) return null;
        return open(context);
    }

    static synchronized LearningData open(Context context) {
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) throw new IllegalStateException("Login required");
        if (active == null || !uid.equals(active.uid)) {
            if (active != null) active.close();
            active = new LearningData(context.getApplicationContext(), uid);
        }
        return active;
    }

    public static synchronized void checkAccount(String current) {
        if (active != null && !active.uid.equals(current)) {
            active.close();
            active = null;
        }
    }

    private LearningData(Context context, String uid) {
        this.uid = uid;
        profile = firebase.getUsersRef().document(uid);
        cache = context.getSharedPreferences("learning_cache_v2_" + uid, Context.MODE_PRIVATE);
        for (Map.Entry<String, ?> entry : cache.getAll().entrySet()) {
            if (entry.getKey().contains("/") && entry.getValue() instanceof String) {
                try {
                    rows.put(entry.getKey(), decode((String) entry.getValue()));
                } catch (JSONException e) {
                    Log.w("LearningData", "Invalid cached entry", e);
                }
            }
        }
        for (String key : cache.getStringSet(PENDING, new HashSet<>())) {
            pending.put(key, ++sequence);
        }
        legacy.addAll(cache.getStringSet("legacy", new HashSet<>()));
        if (!cache.getBoolean("converted", false)) {
            SharedPreferences old = context.getSharedPreferences("vocabulary_part_ii_" + uid, Context.MODE_PRIVATE);
            try {
                Map<String, Map<String, Object>> migrated = VocabularyMigration.migrate(old);
                SharedPreferences.Editor editor = cache.edit();
                migrated.forEach((key, value) -> {
                    if (pending.containsKey(key) || rows.containsKey(key)) return;
                    update(editor, key, value);
                    pending.put(key, ++sequence);
                    legacy.add(key);
                });
                editor.putBoolean("converted", true)
                        .putStringSet(PENDING, new HashSet<>(pending.keySet()))
                        .putStringSet("legacy", new HashSet<>(legacy)).apply();
            } catch (java.io.IOException | JSONException e) {
                Log.e("LearningData", "Could not migrate vocabulary", e);
            }
        }
        for (String group : GROUPS) {
            subscriptions.add(profile.collection(group).addSnapshotListener(WORKER, MetadataChanges.INCLUDE,
                    (snapshot, error) -> {
                        if (error != null) {
                            Log.w("LearningData", "Could not sync " + group, error);
                        } else if (snapshot != null && !snapshot.getMetadata().isFromCache()
                                && !snapshot.getMetadata().hasPendingWrites()) {
                            receive(group, snapshot);
                        }
                    }));
        }
        MAIN.post(upload);
    }

    private synchronized void close() {
        stopped = true;
        for (ListenerRegistration registration : subscriptions) registration.remove();
        MAIN.removeCallbacks(upload);
        MAIN.removeCallbacks(notifyViews);
        callbacks.clear();
    }

    synchronized void observe(Runnable callback) {
        callbacks.add(callback);
    }

    synchronized void remove(Runnable callback) {
        callbacks.remove(callback);
    }

    static String key(String group, String id) {
        return group + "/" + UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8));
    }

    static Map<String, Object> fields(Object... pairs) {
        Map<String, Object> data = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            data.put((String) pairs[i], pairs[i + 1]);
        }
        return data;
    }

    private static Map<String, Object> decode(String value) throws JSONException {
        JSONObject json = new JSONObject(value);
        Map<String, Object> row = new HashMap<>();
        Iterator<String> names = json.keys();
        while (names.hasNext()) {
            String name = names.next();
            Object item = json.get(name);
            if (item instanceof JSONArray) {
                JSONArray array = (JSONArray) item;
                List<String> ids = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) ids.add(array.getString(i));
                item = ids;
            } else if (item instanceof Integer) {
                item = ((Integer) item).longValue();
            }
            row.put(name, item);
        }
        return row;
    }

    synchronized Map<String, Object> get(String key) {
        return rows.get(key);
    }

    synchronized boolean isSynced(String group) {
        return syncedGroups.contains(group);
    }

    synchronized List<Map<String, Object>> list(String group) {
        List<Map<String, Object>> items = new ArrayList<>();
        String prefix = group + "/";
        rows.forEach((key, row) -> {
            if (key.startsWith(prefix)) items.add(row);
        });
        return items;
    }

    synchronized void put(String key, Map<String, Object> value) {
        write(java.util.Collections.singletonMap(key, value));
    }

    synchronized void write(Map<String, Map<String, Object>> changes) {
        if (stopped || changes.isEmpty()) return;
        SharedPreferences.Editor editor = cache.edit();
        changes.forEach((key, value) -> {
            legacy.remove(key);
            update(editor, key, value);
            pending.put(key, ++sequence);
        });
        editor.putStringSet(PENDING, new HashSet<>(pending.keySet()))
                .putStringSet("legacy", new HashSet<>(legacy)).apply();
        MAIN.removeCallbacks(upload);
        MAIN.postDelayed(upload, 100);
    }

    private void update(SharedPreferences.Editor editor, String key, Map<String, Object> value) {
        if (value == null) {
            rows.remove(key);
            editor.remove(key);
        } else {
            rows.put(key, value);
            editor.putString(key, new JSONObject(value).toString());
        }
    }

    private synchronized void flush() {
        if (stopped || uploading || pending.isEmpty() || !uid.equals(firebase.getCurrentUid())) return;
        WriteBatch batch = firebase.getFirestore().batch();
        Map<String, Long> sent = new HashMap<>();
        for (Map.Entry<String, Long> entry : pending.entrySet()) {
            String key = entry.getKey();
            if (legacy.contains(key)) continue;
            String[] path = key.split("/", 2);
            DocumentReference document = profile.collection(path[0]).document(path[1]);
            Map<String, Object> row = rows.get(key);
            if (row == null) batch.delete(document);
            else batch.set(document, row);
            sent.put(key, entry.getValue());
            if (sent.size() == 250) break;
        }
        if (sent.isEmpty()) return;
        uploading = true;
        batch.commit().addOnCompleteListener(WORKER, task -> {
            synchronized (LearningData.this) {
                uploading = false;
                if (stopped) return;
                if (task.isSuccessful()) {
                    sent.forEach(pending::remove);
                    cache.edit().putStringSet(PENDING, new HashSet<>(pending.keySet())).apply();
                    MAIN.post(upload);
                } else {
                    Log.w("LearningData", "Changes remain queued", task.getException());
                    MAIN.postDelayed(upload, 30000);
                }
            }
        });
    }

    private synchronized void receive(String group, QuerySnapshot snapshot) {
        if (stopped || !uid.equals(firebase.getCurrentUid())) return;
        boolean firstSync = syncedGroups.add(group);
        String prefix = group + "/";
        Set<String> removed = new HashSet<>();
        for (String key : rows.keySet()) {
            if (key.startsWith(prefix) && !pending.containsKey(key)) removed.add(key);
        }
        SharedPreferences.Editor editor = cache.edit();
        boolean changed = false;
        boolean reconciling = legacy.stream().anyMatch(key -> key.startsWith(prefix));
        for (DocumentSnapshot doc : snapshot) {
            String key = prefix + doc.getId();
            removed.remove(key);
            Map<String, Object> value = doc.getData();
            if (legacy.contains(key) && value != null) {
                Map<String, Object> local = rows.get(key);
                Object localIds = local == null ? null : local.get("wordIds");
                Object onlineIds = value.get("wordIds");
                if (DECKS.equals(group) && localIds instanceof List && onlineIds instanceof List) {
                    Set<Object> merged = new java.util.LinkedHashSet<>((List<?>) onlineIds);
                    if (merged.addAll((List<?>) localIds)) {
                        value = new HashMap<>(value);
                        value.put("wordIds", new ArrayList<>(merged));
                        update(editor, key, value);
                        changed = true;
                        continue;
                    }
                }
                pending.remove(key);
            }
            if (!pending.containsKey(key) && value != null && !value.equals(rows.get(key))) {
                update(editor, key, value);
                changed = true;
            }
        }
        for (String key : removed) update(editor, key, null);
        if (reconciling) {
            legacy.removeIf(key -> key.startsWith(prefix));
            editor.putStringSet(PENDING, new HashSet<>(pending.keySet()))
                    .putStringSet("legacy", new HashSet<>(legacy));
            MAIN.post(upload);
        }
        if (changed || reconciling || !removed.isEmpty() || firstSync) {
            editor.apply();
            MAIN.removeCallbacks(notifyViews);
            MAIN.postDelayed(notifyViews, 120);
        }
        if (SESSIONS.equals(group) && !rows.containsKey(SESSIONS + "/origin")) {
            put(SESSIONS + "/origin", fields("firstDay", StudyClock.today()));
        }
    }
}
