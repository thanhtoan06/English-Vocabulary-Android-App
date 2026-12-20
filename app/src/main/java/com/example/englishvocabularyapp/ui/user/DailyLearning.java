package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.ListenerRegistration;

public final class DailyLearning {
    public final String date;
    public final long studiedMillis;
    public final long flashcardMillis;
    public final long sessionCount;
    public final long studiedWords;
    public final long masteredWords;
    public final long reviewCount;
    public final long forgot;
    public final long hard;
    public final long remembered;
    public final boolean goalMet;

    private DailyLearning(String date, DocumentSnapshot doc) {
        this.date = date;
        Double minutes = doc.getDouble("minutesLearned");
        studiedMillis = minutes == null ? 0 : Math.max(0L, Math.round(minutes * 60000));
        flashcardMillis = number(doc, "flashcardMillis");
        sessionCount = number(doc, "flashcards.sessionCount");
        studiedWords = number(doc, "flashcards.studiedWords");
        masteredWords = number(doc, "flashcards.masteredWords");
        reviewCount = number(doc, "flashcards.reviewCount");
        forgot = number(doc, "flashcards.forgot");
        hard = number(doc, "flashcards.hard");
        remembered = number(doc, "flashcards.remembered");
        goalMet = Boolean.TRUE.equals(doc.getBoolean("goalMet"));
    }

    private static long number(DocumentSnapshot doc, String field) {
        Long value = doc.getLong(field);
        return value == null ? 0 : value;
    }

    public static ListenerRegistration observe(long timeMillis, EventListener<DailyLearning> listener) {
        FirebaseManager firebase = FirebaseManager.getInstance();
        String uid = firebase.getCurrentUid();
        if (uid == null) throw new IllegalStateException("Login required");
        String date = StudyClock.date(timeMillis);
        return firebase.getFirestore().collection(Constants.COLLECTION_DAILY_STATS)
                .document(uid + "_" + date).addSnapshotListener((doc, error) -> {
                    if (!uid.equals(firebase.getCurrentUid())) return;
                    if (error != null) listener.onEvent(null, error);
                    else if (doc != null) listener.onEvent(new DailyLearning(date, doc), null);
                });
    }
}
