package com.example.englishvocabularyapp.ui.user;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;

final class ExamQuestionCodec {
    private ExamQuestionCodec() {}

    static JSONObject toJson(ExamQuestion question) throws JSONException {
        JSONObject fields = new JSONObject();
        fields.put("type", question.type);
        fields.put("prompt", question.prompt);
        fields.put("correct", question.correct);
        fields.put("instruction", question.instruction);
        fields.put("audio", question.audio);
        if (question.matchWords != null) fields.put("matchWords", new JSONArray(Arrays.asList(question.matchWords)));
        if (question.options != null) fields.put("options", new JSONArray(question.options));
        return fields;
    }

    static ArrayList<ExamQuestion> readRetry(JSONArray rawQuestions, int modeCount) {
        if (rawQuestions == null || rawQuestions.length() == 0) return null;
        ArrayList<ExamQuestion> restored = new ArrayList<>();
        for (int i = 0; i < rawQuestions.length(); i++) {
            JSONObject fields = rawQuestions.optJSONObject(i);
            if (fields == null) return null;
            ExamQuestion question = new ExamQuestion();
            question.type = fields.optInt("type", -1);
            question.prompt = fields.optString("prompt", null);
            question.correct = fields.optString("correct", null);
            question.instruction = fields.optString("instruction", "");
            question.audio = fields.optString("audio", "");
            if (question.audio != null && question.audio.isEmpty()) question.audio = null;
            JSONArray matchWords = fields.optJSONArray("matchWords");
            if (matchWords != null && matchWords.length() == 2) {
                question.matchWords = new String[]{matchWords.optString(0), matchWords.optString(1)};
            }
            JSONArray options = fields.optJSONArray("options");
            if (options != null) {
                question.options = new ArrayList<>();
                for (int j = 0; j < options.length(); j++) {
                    question.options.add(options.optString(j));
                }
            }
            if (question.type < 0 || question.type >= modeCount
                    || question.prompt == null || question.prompt.trim().isEmpty()
                    || question.correct == null || question.correct.trim().isEmpty()) return null;
            if (question.type == 4) {
                if (question.matchWords == null || question.matchWords.length != 2
                        || question.options == null || question.options.size() < 2) return null;
            } else if (question.type != 2) {
                if (question.options == null || question.options.size() < 2) return null;
            } else if (question.options == null) {
                question.options = new ArrayList<>();
            }
            restored.add(question);
        }
        return restored;
    }
}
