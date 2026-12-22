package com.example.englishvocabularyapp.ui.user;

import android.util.Log;

import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.SetOptions;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class PracticeResultHistory {
    private PracticeResultHistory() {
    }

    static void save(VocabularyStore store, PracticeMode mode, int total, int correct,
                     long durationMs, List<VocabularyStore.Word> words) {
        long now = System.currentTimeMillis();
        String date = StudyClock.date(now);
        store.data.put(LearningData.key(LearningData.PRACTICE, UUID.randomUUID().toString()),
                LearningData.fields(
                        "mode", mode.name(),
                        "total", (long) total,
                        "correct", (long) correct,
                        "durationMs", durationMs,
                        "finishedAt", now,
                        "date", date));

        String uid = store.data.uid;
        if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        DocumentReference daily = FirebaseManager.getInstance().getFirestore()
                .collection(Constants.COLLECTION_DAILY_STATS).document(uid + "_" + date);
        FirebaseManager.getInstance().getFirestore().runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(daily);
            Map<String, Object> practiceWords = values(snapshot.get("practiceWords"));
            for (VocabularyStore.Word word : words) {
                String wordKey = UUID.nameUUIDFromBytes(
                        word.id.getBytes(StandardCharsets.UTF_8)).toString();
                practiceWords.put(wordKey, LearningData.fields(
                        "uid", uid,
                        "date", date,
                        "wordId", word.id,
                        "mode", mode.name(),
                        "finishedAt", now));
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("uid", uid);
            updates.put("date", date);
            updates.put("practiceWords", practiceWords);
            updates.put("updatedAt", FieldValue.serverTimestamp());
            transaction.set(daily, updates, SetOptions.merge());
            return null;
        }).addOnFailureListener(error ->
                Log.e("PracticeResultHistory", "Could not save practiced words", error));
    }

    private static Map<String, Object> values(Object value) {
        Map<String, Object> result = new HashMap<>();
        if (value instanceof Map) {
            Map<?, ?> source = (Map<?, ?>) value;
            for (Map.Entry<?, ?> entry : source.entrySet()) {
                if (entry.getKey() instanceof String) {
                    result.put((String) entry.getKey(), entry.getValue());
                }
            }
        }
        return result;
    }
}
