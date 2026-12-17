package com.example.englishvocabularyapp.ui.admin;

import com.google.android.gms.tasks.Task;
import com.google.firebase.functions.FirebaseFunctions;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class AdminOverviewStats {
    final long accounts;
    final long topics;
    final long words;
    final List<DailyActivityChartView.Point> dailyActivity;

    private AdminOverviewStats(Map<String, Object> values) {
        accounts = count(values, "accounts");
        topics = count(values, "topics");
        words = count(values, "words");
        dailyActivity = dailyActivity(values.get("dailyActivity"));
    }

    static Task<AdminOverviewStats> load(String startDate, String endDate) {
        Map<String, Object> request = new HashMap<>();
        request.put("startDate", startDate);
        request.put("endDate", endDate);
        return FirebaseFunctions.getInstance().getHttpsCallable("getAdminOverviewStats")
                .call(request)
                .continueWith(task -> {
                    if (!task.isSuccessful()) {
                        throw task.getException();
                    }
                    Object data = task.getResult().getData();
                    if (!(data instanceof Map)) {
                        throw new IllegalStateException("Dữ liệu thống kê không hợp lệ.");
                    }
                    Map<?, ?> rawValues = (Map<?, ?>) data;
                    Map<String, Object> values = new HashMap<>();
                    for (Map.Entry<?, ?> entry : rawValues.entrySet()) {
                        if (entry.getKey() instanceof String) {
                            values.put((String) entry.getKey(), entry.getValue());
                        }
                    }
                    return new AdminOverviewStats(values);
                });
    }

    private static List<DailyActivityChartView.Point> dailyActivity(Object value) {
        if (!(value instanceof List)) {
            throw new IllegalStateException("Thiếu dữ liệu hoạt động theo ngày.");
        }
        List<DailyActivityChartView.Point> points = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (!(item instanceof Map)) {
                throw new IllegalStateException("Dữ liệu hoạt động theo ngày không hợp lệ.");
            }
            Map<?, ?> day = (Map<?, ?>) item;
            Object date = day.get("date");
            Object percentage = day.get("percentage");
            Object activeAccounts = day.get("activeAccounts");
            if (!(date instanceof String)
                    || !(percentage instanceof Number)
                    || !(activeAccounts instanceof Number)) {
                throw new IllegalStateException("Thiếu dữ liệu tỷ lệ hoạt động theo ngày.");
            }
            points.add(new DailyActivityChartView.Point(
                    (String) date,
                    ((Number) percentage).floatValue(),
                    ((Number) activeAccounts).longValue()));
        }
        return Collections.unmodifiableList(points);
    }

    private static long count(Map<String, Object> values, String key) {
        Object value = values.get(key);
        if (!(value instanceof Number)) {
            throw new IllegalStateException("Thiếu chỉ số thống kê: " + key);
        }
        return Math.max(0, ((Number) value).longValue());
    }
}
