package com.example.englishvocabularyapp.ui.admin;

import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.AggregateQuerySnapshot;
import com.google.firebase.firestore.AggregateSource;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.TimeZone;

final class AdminOverviewStats {
    final long accounts;
    final long topics;
    final long words;
    final List<DailyActivityChartView.Point> dailyActivity;

    private AdminOverviewStats(long accounts, long topics, long words,
            List<DailyActivityChartView.Point> dailyActivity) {
        this.accounts = accounts;
        this.topics = topics;
        this.words = words;
        this.dailyActivity = dailyActivity;
    }

    static Task<AdminOverviewStats> load(String startDate, String endDate) {
        FirebaseManager firebase = FirebaseManager.getInstance();
        Task<QuerySnapshot> accounts = firebase.getUsersRef()
                .whereEqualTo(Constants.FIELD_ROLE, Constants.ROLE_USER)
                .get();
        Task<AggregateQuerySnapshot> topics = firebase.getTopicsRef().count().get(AggregateSource.SERVER);
        Task<AggregateQuerySnapshot> words = firebase.getWordsRef().count().get(AggregateSource.SERVER);
        Task<QuerySnapshot> activity = firebase.getFirestore()
                .collection(Constants.COLLECTION_DAILY_ACTIVE_EVENTS)
                .whereGreaterThanOrEqualTo("date", startDate)
                .whereLessThanOrEqualTo("date", endDate)
                .get();

        return Tasks.whenAllSuccess(accounts, topics, words, activity)
                .continueWith(task -> {
                    if (!task.isSuccessful()) {
                        throw task.getException();
                    }
                    List<Object> results = task.getResult();
                    QuerySnapshot accountSnapshot = (QuerySnapshot) results.get(0);
                    Set<String> activeLearners = new HashSet<>();
                    for (DocumentSnapshot account : accountSnapshot.getDocuments()) {
                        if (!Boolean.TRUE.equals(account.get(Constants.FIELD_LOCKED))) {
                            activeLearners.add(account.getId());
                        }
                    }
                    long accountCount = activeLearners.size();
                    long topicCount = ((AggregateQuerySnapshot) results.get(1)).getCount();
                    long wordCount = ((AggregateQuerySnapshot) results.get(2)).getCount();
                    QuerySnapshot events = (QuerySnapshot) results.get(3);
                    Map<String, Long> activityByDate = new HashMap<>();
                    for (DocumentSnapshot event : events.getDocuments()) {
                        String date = event.getString("date");
                        String uid = event.getString("uid");
                        if (date != null && uid != null && activeLearners.contains(uid)) {
                            Long current = activityByDate.get(date);
                            activityByDate.put(date, current == null ? 1 : current + 1);
                        }
                    }
                    return new AdminOverviewStats(accountCount, topicCount, wordCount,
                            dailyActivity(startDate, endDate, activityByDate, accountCount));
                });
    }

    private static List<DailyActivityChartView.Point> dailyActivity(
            String startDate, String endDate, Map<String, Long> activityByDate, long accounts) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        Date start;
        Date end;
        try {
            start = format.parse(startDate);
            end = format.parse(endDate);
        } catch (ParseException error) {
            throw new IllegalArgumentException("Invalid statistics date range.", error);
        }

        Calendar day = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        day.setTime(start);
        List<DailyActivityChartView.Point> points = new ArrayList<>();
        while (!day.getTime().after(end)) {
            String date = format.format(day.getTime());
            Long recorded = activityByDate.get(date);
            long activeAccounts = Math.min(recorded == null ? 0 : recorded, accounts);
            float percentage = accounts == 0 ? 0 : activeAccounts * 100f / accounts;
            points.add(new DailyActivityChartView.Point(date, percentage, activeAccounts));
            day.add(Calendar.DAY_OF_YEAR, 1);
        }
        return Collections.unmodifiableList(points);
    }
}
