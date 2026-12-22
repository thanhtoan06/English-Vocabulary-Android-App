package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.List;
import java.util.Map;

final class ExamHistory {
    private ExamHistory() {}

    static JSONArray load(Context context, String uid) {
        JSONArray result = new JSONArray();
        if (uid == null) return result;
        LearningData data = LearningData.get(context);
        if (data == null) return result;
        List<Map<String, Object>> rows = data.list(LearningData.EXAMS);
        rows.sort((a, b) -> Long.compare(longValue(a.get("time")), longValue(b.get("time"))));
        for (Map<String, Object> row : rows) {
            Object payload = row.get("payload");
            if (payload instanceof String) {
                try {
                    result.put(new JSONObject((String) payload));
                } catch (JSONException ignored) {}
            }
        }
        return result;
    }

    private static long longValue(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        return 0L;
    }
}
