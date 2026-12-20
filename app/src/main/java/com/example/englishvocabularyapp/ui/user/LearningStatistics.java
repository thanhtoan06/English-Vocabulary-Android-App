package com.example.englishvocabularyapp.ui.user;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Map;

final class LearningStatistics {
    private static final String[] MODES = {"EN_VI", "VI_EN", "FILL", "LISTEN", "MATCH"};

    static final class Accuracy {
        final long[] totals = new long[MODES.length];
        final long[] correct = new long[MODES.length];

        long totalQuestions() {
            long total = 0;
            for (long value : totals) total += value;
            return total;
        }

        long correctQuestions() {
            long total = 0;
            for (long value : correct) total += value;
            return total;
        }

        int percent(int mode) {
            return totals[mode] == 0 ? 0
                    : (int) Math.round(correct[mode] * 100.0 / totals[mode]);
        }

        void add(int mode, long total, long right) {
            if (mode < 0 || mode >= MODES.length || total <= 0 || right < 0 || right > total) return;
            totals[mode] += total;
            correct[mode] += right;
        }
    }

    private LearningStatistics() {}

    static Accuracy accuracy(JSONArray exams, List<Map<String, Object>> practice, String date) {
        Accuracy result = new Accuracy();
        if (exams != null) {
            for (int i = 0; i < exams.length(); i++) {
                JSONObject exam = exams.optJSONObject(i);
                if (exam == null) continue;
                long time = exam.optLong("time", 0);
                if (date != null && (time <= 0 || !date.equals(StudyClock.date(time)))) continue;
                JSONArray totals = exam.optJSONArray("totals");
                JSONArray correct = exam.optJSONArray("right");
                if (totals == null || correct == null) continue;
                for (int mode = 0; mode < MODES.length; mode++) {
                    result.add(mode, totals.optLong(mode), correct.optLong(mode));
                }
            }
        }
        if (practice != null) {
            for (Map<String, Object> row : practice) {
                if (date != null && !date.equals(row.get("date"))) continue;
                int mode = modeIndex(row.get("mode"));
                if (mode < 0) continue;
                Object totalValue = row.get("total");
                Object correctValue = row.get("correct");
                if (!(totalValue instanceof Number) || !(correctValue instanceof Number)) continue;
                result.add(mode, ((Number) totalValue).longValue(),
                        ((Number) correctValue).longValue());
            }
        }
        return result;
    }

    private static int modeIndex(Object value) {
        if (!(value instanceof String)) return -1;
        for (int i = 0; i < MODES.length; i++) {
            if (MODES[i].equals(value)) return i;
        }
        return -1;
    }

}
