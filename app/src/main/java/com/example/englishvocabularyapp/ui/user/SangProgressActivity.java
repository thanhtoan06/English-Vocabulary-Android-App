package com.example.englishvocabularyapp.ui.user;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.Constants;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.DocumentSnapshot;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

public class SangProgressActivity extends SangActivity {
    private static final long DAY = 86400000L;

    @Override int activeTab() { return R.id.nav_practice; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FirebaseManager firebase = FirebaseManager.getInstance();
        String uid = firebase.getCurrentUid();
        if (uid == null) { finish(); return; }
        screen("Thống kê cá nhân");
        text(section("Tiến độ học", R.color.primary_light), "Đang tải thời gian học…");
        firebase.getFirestore().collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnCompleteListener(this, profile -> {
                    Long goal = profile.isSuccessful() ? profile.getResult().getLong("dailyGoalMinutes") : null;
                    int minutes = goal != null && goal > 0 ? goal.intValue() : Constants.DEFAULT_DAILY_GOAL_MINUTES;
                    firebase.getFirestore().collection(Constants.COLLECTION_DAILY_STATS)
                            .whereEqualTo("uid", uid).get().addOnCompleteListener(this, task -> {
                                if (!uid.equals(firebase.getCurrentUid())) { finish(); return; }
                                Map<String, Double> daily = new HashMap<>();
                                if (task.isSuccessful()) for (DocumentSnapshot row : task.getResult()) {
                                    String date = row.getString("date");
                                    Double amount = row.getDouble("minutesLearned");
                                    if (date != null && amount != null) daily.put(date, amount);
                                }
                                render(uid, minutes, daily, task.isSuccessful());
                            });
                });
    }

    private void render(String uid, int goal, Map<String, Double> daily, boolean loaded) {
        screen("Thống kê cá nhân");
        VocabularyStore store = new VocabularyStore(this);
        JSONArray exams = SangExamActivity.history(this, uid);
        List<Map<String, Object>> practice = store.data.list(LearningData.PRACTICE);
        LinearLayout overview = section("Tổng quan", R.color.primary_light, R.drawable.art_review);
        metricRow(overview, "Từ đã thuộc", String.valueOf(store.reviewed(true).size()),
                "Phiên luyện tập", String.valueOf(practice.size()));
        metricRow(overview, "Bài thi đã nộp", String.valueOf(exams.length()), "Tích lũy",
                loaded ? String.format(Locale.getDefault(), "%.1f phút",
                        daily.values().stream().mapToDouble(Double::doubleValue).sum()) : "—");
        if (loaded) {
            Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            long now = calendar.getTimeInMillis();
            long current = 0, longest = 0, chain = 0;
            List<String> dates = new ArrayList<>(daily.keySet());
            Collections.sort(dates);
            String previous = "";
            for (String day : dates) {
                double minutes = daily.get(day);
                if (minutes < goal) continue;
                try {
                    java.text.SimpleDateFormat parser = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
                    parser.setTimeZone(calendar.getTimeZone());
                    chain = previous.isEmpty() || parser.parse(day).getTime() - parser.parse(previous).getTime() != DAY
                            ? 1 : chain + 1;
                    previous = day;
                    longest = Math.max(longest, chain);
                } catch (java.text.ParseException ignored) { }
            }
            long cursor = daily.getOrDefault(StudyClock.date(now), 0.0) >= goal ? now : now - DAY;
            // Keep yesterday's streak while today is still in progress.
            while (daily.getOrDefault(StudyClock.date(cursor), 0.0) >= goal) { current++; cursor -= DAY; }
            metricRow(section("Chuỗi ngày học", R.color.peach), "Hiện tại", current + " ngày",
                    "Dài nhất", longest + " ngày");
            LinearLayout week = section("Thời gian học trong tuần", R.color.secondary_light);
            badge(week, "Mục tiêu · " + goal + " phút/ngày", R.drawable.bg_mint, R.color.secondary);
            int offset = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            double[] weeklyMinutes = new double[7];
            for (int i = 0; i < 7; i++) {
                weeklyMinutes[i] = daily.getOrDefault(StudyClock.date(now + (i - offset) * DAY), 0.0);
            }
            addWeeklyChart(week, weeklyMinutes, goal, offset);
        } else text(section("Thời gian và chuỗi ngày", R.color.peach), "Chưa tải được dữ liệu. Mở lại khi có mạng.");
        LinearLayout accuracy = section("Tỷ lệ trả lời đúng", R.color.primary_light);
        String[] modes = {"Anh → Việt", "Việt → Anh", "Điền từ", "Nghe chọn từ", "Nối từ và nghĩa"};
        int[] right = new int[5], totals = new int[5];
        for (int i = 0; i < exams.length(); i++) {
            JSONObject entry = exams.optJSONObject(i);
            if (entry == null) continue;
            JSONArray t = entry.optJSONArray("totals"), r = entry.optJSONArray("right");
            if (t == null || r == null) continue;
            for (int m = 0; m < 5; m++) { totals[m] += t.optInt(m); right[m] += r.optInt(m); }
        }
        List<String> modeNames = Arrays.asList("EN_VI", "VI_EN", "FILL", "LISTEN", "MATCH");
        for (Map<String, Object> row : practice) {
            int mode = modeNames.indexOf(row.get("mode"));
            if (mode >= 0 && row.get("total") instanceof Number && row.get("correct") instanceof Number) {
                totals[mode] += ((Number) row.get("total")).intValue();
                right[mode] += ((Number) row.get("correct")).intValue();
            }
        }
        for (int i = 0; i < 5; i++) {
            if (totals[i] == 0) text(accuracy, modes[i] + " · Chưa có dữ liệu");
            else {
                int percent = (int) Math.round(right[i] * 100.0 / totals[i]);
                bar(accuracy, modes[i] + " · " + percent + "%", percent);
            }
        }
    }

    private void metricRow(LinearLayout parent, String firstLabel, String first,
            String secondLabel, String second) {
        LinearLayout row = new LinearLayout(this);
        metric(row, firstLabel, first, R.drawable.bg_tint, R.color.primary_dark, false);
        metric(row, secondLabel, second, R.drawable.bg_mint, R.color.secondary, true);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(8);
        parent.addView(row, layout);
    }

    private void metric(LinearLayout row, String label, String value, int background, int tint, boolean second) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundResource(background);
        column.setPadding(dp(12), dp(6), dp(12), dp(6));
        TextView amount = text(column, value);
        amount.setTextColor(getColor(tint));
        amount.setTextSize(23);
        amount.setTypeface(null, android.graphics.Typeface.BOLD);
        text(column, label).setTextSize(14);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, -1, 1f);
        if (second) layout.setMarginStart(dp(8));
        row.addView(column, layout);
    }

    private void addWeeklyChart(LinearLayout parent, double[] values, int goal, int today) {
        SangWeekChart chart = new SangWeekChart(this, values, goal, today);
        chart.setBackgroundResource(R.drawable.bg_tint);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, dp(164));
        layout.topMargin = dp(12);
        parent.addView(chart, layout);
    }

    private void bar(LinearLayout parent, String label, int value) {
        text(parent, label);
        com.google.android.material.progressindicator.LinearProgressIndicator bar =
                new com.google.android.material.progressindicator.LinearProgressIndicator(this);
        bar.setIndicatorColor(getColor(R.color.primary));
        bar.setTrackColor(getColor(R.color.surface));
        bar.setTrackCornerRadius(dp(3));
        bar.setMax(100);
        bar.setProgress(value);
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dp(8)));
    }
}
