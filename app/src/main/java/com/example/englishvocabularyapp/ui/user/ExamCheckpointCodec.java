package com.example.englishvocabularyapp.ui.user;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ExamCheckpointCodec {

    private ExamCheckpointCodec() {
    }

    static State read(DocumentSnapshot document, int modeCount) {
        Object rawQuestions = document.get("questions");
        if (!(rawQuestions instanceof List) || ((List<?>) rawQuestions).isEmpty()) return null;

        ArrayList<ExamQuestion> questions = new ArrayList<>();
        for (Object value : (List<?>) rawQuestions) {
            if (!(value instanceof Map)) return null;
            Map<?, ?> fields = (Map<?, ?>) value;
            Object type = fields.get("type");
            if (!(type instanceof Number)) return null;
            ExamQuestion question = new ExamQuestion();
            question.type = ((Number) type).intValue();
            question.prompt = stringValue(fields.get("prompt"));
            question.correct = stringValue(fields.get("correct"));
            question.audio = stringValue(fields.get("audio"));
            question.matchWords = stringArray(fields.get("matchWords"));
            question.options = stringList(fields.get("options"));
            question.instruction = stringValue(fields.get("instruction"));
            if (question.type == 2 && question.options == null) {
                question.options = new ArrayList<>();
            }
            if (question.type < 0 || question.type >= modeCount || question.correct == null
                    || question.options == null
                    || (question.type == 4 && (question.matchWords == null
                    || question.matchWords.length != 2 || question.options.size() < 2))) return null;
            questions.add(question);
        }

        String[] answers = new String[questions.size()];
        Object rawAnswers = document.get("answers");
        if (rawAnswers instanceof List) {
            List<?> savedAnswers = (List<?>) rawAnswers;
            for (int i = 0; i < Math.min(savedAnswers.size(), answers.length); i++) {
                String answer = stringValue(savedAnswers.get(i));
                answers[i] = answer == null || answer.isEmpty() ? null : answer;
            }
        }
        Object rawIndex = document.get("index");
        Number savedIndex = rawIndex instanceof Number ? (Number) rawIndex : null;
        int index = savedIndex == null ? 0
                : Math.max(0, Math.min(savedIndex.intValue(), questions.size() - 1));
        Object rawDeadline = document.get("deadline");
        Number savedDeadline = rawDeadline instanceof Number ? (Number) rawDeadline : null;
        long deadline = savedDeadline == null ? 0L : savedDeadline.longValue();
        boolean submitted = Boolean.TRUE.equals(document.getBoolean("submitted"));
        return new State(questions, answers, index, deadline, submitted);
    }

    static Map<String, Object> write(String uid, List<ExamQuestion> questions, String[] answers,
            int index, long deadline, boolean submitted) {
        List<Map<String, Object>> savedQuestions = new ArrayList<>();
        for (ExamQuestion question : questions) {
            Map<String, Object> fields = new HashMap<>();
            fields.put("type", (long) question.type);
            fields.put("prompt", question.prompt);
            fields.put("correct", question.correct);
            fields.put("instruction", question.instruction);
            fields.put("audio", question.audio);
            fields.put("matchWords", question.matchWords == null
                    ? Collections.emptyList() : Arrays.asList(question.matchWords));
            fields.put("options", question.options);
            savedQuestions.add(fields);
        }
        List<String> savedAnswers = new ArrayList<>();
        for (String answer : answers) savedAnswers.add(answer == null ? "" : answer);
        Map<String, Object> values = new HashMap<>();
        values.put("uid", uid);
        values.put("questions", savedQuestions);
        values.put("answers", savedAnswers);
        values.put("index", (long) index);
        values.put("deadline", deadline);
        values.put("submitted", submitted);
        values.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        return values;
    }

    private static String stringValue(Object value) {
        return value instanceof String ? (String) value : null;
    }

    private static ArrayList<String> stringList(Object value) {
        if (!(value instanceof List)) return null;
        ArrayList<String> result = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (!(item instanceof String)) return null;
            result.add((String) item);
        }
        return result;
    }

    private static String[] stringArray(Object value) {
        if (value == null) return null;
        ArrayList<String> values = stringList(value);
        return values == null ? null : values.toArray(new String[0]);
    }

    static final class State {
        final ArrayList<ExamQuestion> questions;
        final String[] answers;
        final int index;
        final long deadline;
        final boolean submitted;

        State(ArrayList<ExamQuestion> questions, String[] answers, int index, long deadline,
                boolean submitted) {
            this.questions = questions;
            this.answers = answers;
            this.index = index;
            this.deadline = deadline;
            this.submitted = submitted;
        }
    }
}
