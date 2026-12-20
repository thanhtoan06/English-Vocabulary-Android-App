package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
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
    private static LearningData active;

    private final Map<String, Map<String, Object>> rows = new LinkedHashMap<>();
    private final Map<String, Long> pending = new LinkedHashMap<>();
    private final Set<String> syncedGroups = new HashSet<>();
    private final List<ListenerRegistration> subscriptions = new ArrayList<>();
    private final Set<Runnable> callbacks = new HashSet<>();
    private final FirebaseManager firebase = FirebaseManager.getInstance();
    private final DocumentReference profile;
    final String uid;
    private long sequence;
    private boolean stopped;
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
            active = new LearningData(uid);
        }
        return active;
    }

    public static synchronized void checkAccount(String current) {
        if (active != null && !active.uid.equals(current)) {
            active.close();
            active = null;
        }
    }

    private LearningData(String uid) {
        this.uid = uid;
        profile = firebase.getUsersRef().document(uid);
        for (String group : GROUPS) {
            subscriptions.add(profile.collection(group).addSnapshotListener(WORKER, MetadataChanges.INCLUDE,
                    (snapshot, error) -> {
                        if (error != null) {
                            Log.e("LearningData", "Could not sync " + group, error);
                        } else if (snapshot != null) {
                            receive(group, snapshot);
                        }
                    }));
        }
    }

    private synchronized void close() {
        stopped = true;
        for (ListenerRegistration registration : subscriptions) registration.remove();
        MAIN.removeCallbacks(notifyViews);
        callbacks.clear();
        notifyAll();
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

    synchronized Map<String, Object> get(String key) {
        return rows.get(key);
    }

    synchronized boolean isSynced(String group) {
        return syncedGroups.contains(group);
    }

    synchronized boolean awaitSynced(List<String> groups, long timeoutMillis) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (!stopped && !syncedGroups.containsAll(groups)) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0L) return false;
            long millis = TimeUnit.NANOSECONDS.toMillis(remaining);
            int nanos = (int) (remaining - TimeUnit.MILLISECONDS.toNanos(millis));
            wait(millis, nanos);
        }
        return !stopped && syncedGroups.containsAll(groups);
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

        List<Map.Entry<String, Map<String, Object>>> entries = new ArrayList<>(changes.entrySet());
        Map<String, Map<String, Object>> previousRows = new HashMap<>();
        Set<String> previouslyMissing = new HashSet<>();
        for (Map.Entry<String, Map<String, Object>> entry : entries) {
            String key = entry.getKey();
            if (rows.containsKey(key)) previousRows.put(key, new HashMap<>(rows.get(key)));
            else previouslyMissing.add(key);
            Map<String, Object> value = entry.getValue();
            if (value == null) rows.remove(key);
            else rows.put(key, new HashMap<>(value));
            pending.put(key, ++sequence);
        }
        MAIN.removeCallbacks(notifyViews);
        MAIN.post(notifyViews);

        for (int start = 0; start < entries.size(); start += 450) {
            int end = Math.min(start + 450, entries.size());
            WriteBatch batch = firebase.getFirestore().batch();
            Map<String, Long> sent = new HashMap<>();
            for (int index = start; index < end; index++) {
                Map.Entry<String, Map<String, Object>> entry = entries.get(index);
                String[] path = entry.getKey().split("/", 2);
                if (path.length != 2 || !GROUPS.contains(path[0])) {
                    Log.e("LearningData", "Invalid Firebase data key: " + entry.getKey());
                    continue;
                }
                DocumentReference document = profile.collection(path[0]).document(path[1]);
                Map<String, Object> value = entry.getValue();
                if (value == null) batch.delete(document);
                else batch.set(document, value);
                sent.put(entry.getKey(), pending.get(entry.getKey()));
            }
            if (sent.isEmpty()) continue;
            batch.commit().addOnCompleteListener(WORKER, task -> {
                synchronized (LearningData.this) {
                    if (stopped) return;
                    if (task.isSuccessful()) {
                        sent.forEach((key, version) -> {
                            if (version.equals(pending.get(key))) pending.remove(key);
                        });
                    } else {
                        Log.e("LearningData", "Could not save changes to Firebase", task.getException());
                        boolean rolledBack = false;
                        for (Map.Entry<String, Long> entry : sent.entrySet()) {
                            String key = entry.getKey();
                            if (!entry.getValue().equals(pending.get(key))) continue;
                            pending.remove(key);
                            if (previouslyMissing.contains(key)) rows.remove(key);
                            else rows.put(key, previousRows.get(key));
                            rolledBack = true;
                        }
                        if (rolledBack) {
                            MAIN.removeCallbacks(notifyViews);
                            MAIN.post(notifyViews);
                        }
                    }
                }
            });
        }
    }

    private synchronized void receive(String group, QuerySnapshot snapshot) {
        if (stopped || !uid.equals(firebase.getCurrentUid())) return;
        boolean firstSnapshot = !syncedGroups.contains(group);
        boolean fromServer = !snapshot.getMetadata().isFromCache()
                && !snapshot.getMetadata().hasPendingWrites();
        if (fromServer && syncedGroups.add(group)) notifyAll();

        String prefix = group + "/";
        Set<String> removed = new HashSet<>();
        for (String key : rows.keySet()) {
            if (key.startsWith(prefix) && !pending.containsKey(key)) removed.add(key);
        }

        boolean changed = false;
        for (DocumentSnapshot document : snapshot) {
            String key = prefix + document.getId();
            removed.remove(key);
            Map<String, Object> value = document.getData();
            if (!pending.containsKey(key) && value != null && !value.equals(rows.get(key))) {
                rows.put(key, value);
                changed = true;
            }
        }
        for (String key : removed) {
            rows.remove(key);
            changed = true;
        }

        if (changed || firstSnapshot || fromServer) {
            MAIN.removeCallbacks(notifyViews);
            MAIN.postDelayed(notifyViews, 120);
        }
        if (SESSIONS.equals(group) && fromServer && !rows.containsKey(SESSIONS + "/origin")) {
            put(SESSIONS + "/origin", fields("firstDay", StudyClock.today()));
        }
    }
}
