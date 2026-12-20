package com.example.englishvocabularyapp.ui.user;

import android.os.SystemClock;
import android.util.Log;

import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

final class StudyClock {
    private static final long DAY = 86400000L;
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private final String uid;
    private String session;
    private String word;
    private boolean foreground;
    private long started = -1;

    StudyClock(String uid) {
        this.uid = uid;
    }

    static long today() {
        return dayOf(System.currentTimeMillis());
    }

    static long dayOf(long time) {
        return (time + ZONE.getOffset(time)) / DAY;
    }

    static long untilMidnight(long time) {
        return DAY - Math.floorMod(time + ZONE.getOffset(time), DAY);
    }

    static String date(long time) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(ZONE);
        return format.format(new Date(time));
    }

    void resume() {
        foreground = true;
        if (word != null && started < 0) started = SystemClock.elapsedRealtime();
    }

    void pause() {
        foreground = false;
        record(0);
    }

    void show(String id) {
        if (session == null) session = UUID.randomUUID().toString();
        word = id;
        if (foreground) resume();
    }

    void leave(boolean endSession, int rating) {
        record(rating);
        word = null;
        if (endSession) session = null;
    }

    static void recordDuration(String uid, long durationMillis) {
        if (uid == null || durationMillis <= 0L || !uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            return;
        }
        long remaining = durationMillis;
        long time = System.currentTimeMillis() - remaining;
        while (remaining > 0) {
            long duration = Math.min(remaining, untilMidnight(time));
            saveMinutesOnly(uid, time, duration);
            remaining -= duration;
            time += duration;
        }
    }

    private static void saveMinutesOnly(String uid, long time, long duration) {
        FirebaseFirestore db = FirebaseManager.getInstance().getFirestore();
        String day = date(time);
        DocumentReference stats = db.collection(Constants.COLLECTION_DAILY_STATS).document(uid + "_" + day);
        db.runTransaction(transaction -> {
            DocumentSnapshot daily = transaction.get(stats);
            Map<String, Object> dailyValues = new HashMap<>();
            dailyValues.put("uid", uid);
            dailyValues.put("date", day);
            dailyValues.put("minutesLearned",
                    numberAsDouble(daily.get("minutesLearned")) + duration / 60000.0);
            dailyValues.put("updatedAt", FieldValue.serverTimestamp());
            transaction.set(stats, dailyValues, SetOptions.merge());
            return null;
        }).addOnFailureListener(e -> Log.e("StudyClock", "Cannot save study time", e));
    }

    private void record(int rating) {
        if (started < 0 || word == null) return;
        long remaining = Math.max(1L, SystemClock.elapsedRealtime() - started);
        started = -1;
        if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) return;
        long time = System.currentTimeMillis() - remaining;
        while (remaining > 0) {
            long duration = Math.min(remaining, untilMidnight(time));
            save(time, duration, duration == remaining ? rating : 0);
            remaining -= duration;
            time += duration;
        }
    }

    private void save(long time, long duration, int rating) {
        FirebaseFirestore db = FirebaseManager.getInstance().getFirestore();
        String day = date(time);
        DocumentReference stats = db.collection(Constants.COLLECTION_DAILY_STATS).document(uid + "_" + day);
        String currentSession = session;
        String currentWord = word;

        db.runTransaction(transaction -> {
            DocumentSnapshot daily = transaction.get(stats);
            Map<String, Object> flashcards = values(daily.get("flashcards"));
            Map<String, Object> sessions = values(daily.get("flashcardSessions"));
            Map<String, Object> words = values(daily.get("flashcardWords"));
            Map<String, Object> sessionValues = values(sessions.get(currentSession));
            String wordKey = stableId(currentWord);
            Map<String, Object> wordValues = values(words.get(wordKey));
            long sessionCount = number(flashcards.get("sessionCount"));
            long studiedWords = number(flashcards.get("studiedWords"));
            long masteredWords = number(flashcards.get("masteredWords"));
            long reviewCount = number(flashcards.get("reviewCount"));
            long forgot = number(flashcards.get("forgot"));
            long hard = number(flashcards.get("hard"));
            long remembered = number(flashcards.get("remembered"));
            if (!sessions.containsKey(currentSession)) {
                sessionCount++;
            }

            long sessionDuration = number(sessionValues.get("durationMs")) + duration;
            long sessionReviews = number(sessionValues.get("reviewCount"));
            if (rating != 0) {
                reviewCount++;
                sessionReviews++;
                String outcome = rating == 1 ? "forgot" : rating == 3 ? "hard" : "remembered";
                if (rating == 1) {
                    forgot++;
                } else if (rating == 3) {
                    hard++;
                } else {
                    remembered++;
                }
                if (!words.containsKey(wordKey)) {
                    studiedWords++;
                }

                long reviewedAt = time + duration;
                long previousRating = number(wordValues.get("rating"));
                long previousReview = words.containsKey(wordKey)
                        ? number(wordValues.get("reviewedAt")) : Long.MIN_VALUE;
                if (!words.containsKey(wordKey) || reviewedAt >= previousReview) {
                    masteredWords += (rating == 7 ? 1 : 0) - (previousRating == 7 ? 1 : 0);
                    words.put(wordKey, LearningData.fields(
                            "uid", uid,
                            "date", day,
                            "wordId", currentWord,
                            "rating", (long) rating,
                            "outcome", outcome,
                            "reviewedAt", reviewedAt));
                }
            }

            flashcards.put("sessionCount", sessionCount);
            flashcards.put("studiedWords", studiedWords);
            flashcards.put("masteredWords", masteredWords);
            flashcards.put("reviewCount", reviewCount);
            flashcards.put("forgot", forgot);
            flashcards.put("hard", hard);
            flashcards.put("remembered", remembered);
            sessionValues.put("durationMs", sessionDuration);
            sessionValues.put("reviewCount", sessionReviews);
            sessions.put(currentSession, sessionValues);

            Map<String, Object> dailyValues = new HashMap<>();
            dailyValues.put("uid", uid);
            dailyValues.put("date", day);
            dailyValues.put("minutesLearned",
                    numberAsDouble(daily.get("minutesLearned")) + duration / 60000.0);
            dailyValues.put("flashcardMillis", number(daily.get("flashcardMillis")) + duration);
            dailyValues.put("flashcards", flashcards);
            dailyValues.put("flashcardSessions", sessions);
            dailyValues.put("flashcardWords", words);
            dailyValues.put("updatedAt", FieldValue.serverTimestamp());
            transaction.set(stats, dailyValues, SetOptions.merge());
            return null;
        }).addOnFailureListener(e -> Log.e("StudyClock", "Cannot save study time", e));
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

    private static long number(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }

    private static double numberAsDouble(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
    }

    private static String stableId(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .toString();
    }
}
