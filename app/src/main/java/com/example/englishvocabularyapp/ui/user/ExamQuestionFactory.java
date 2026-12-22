package com.example.englishvocabularyapp.ui.user;

import android.content.Context;

import com.example.englishvocabularyapp.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

final class ExamQuestionFactory {
    private final Context context;
    private final VocabularyStore store;

    ExamQuestionFactory(Context context, VocabularyStore store) {
        this.context = context;
        this.store = store;
    }

    ExamQuestion create(int type, List<VocabularyStore.Word> pool, int position, Random random) {
        VocabularyStore.Word word = pool.get(position);
        ExamQuestion item = new ExamQuestion();
        item.type = type;
        if (type == 4) {
            for (int step = 1; step < pool.size(); step++) {
                VocabularyStore.Word other = pool.get((position + step) % pool.size());
                if (PracticeQuestion.normalize(word.summary()).equals(
                        PracticeQuestion.normalize(other.summary()))
                        || PracticeQuestion.normalize(word.english).equals(
                        PracticeQuestion.normalize(other.english))) continue;
                item.prompt = word.english + "   /   " + other.english;
                item.matchWords = new String[]{word.english, other.english};
                item.options = new ArrayList<>(Arrays.asList(word.summary(), other.summary()));
                Collections.shuffle(item.options, random);
                item.correct = word.summary() + "\n" + other.summary();
                item.instruction = context.getString(R.string.exam_match_instruction);
                return item;
            }
            return null;
        }
        PracticeQuestion q = PracticeQuestion.create(
                PracticeQuestion.Type.values()[type], word, pool, store, random);
        if (type == 2) {
            item.type = 2;
            item.prompt = word.summary() + (q.blankExample == null ? "" : "\n" + q.blankExample);
            item.correct = word.english;
            item.instruction = context.getString(R.string.practice_ask_fill);
            item.options = new ArrayList<>();
        } else {
            if (q.options.size() < 2) return null;
            item.prompt = type == 0 ? word.english : type == 1 ? word.summary()
                    : context.getString(R.string.practice_listen_replay);
            item.options = new ArrayList<>(q.options);
            item.correct = q.options.get(q.correctIndex);
            item.instruction = type == 0 ? context.getString(R.string.practice_ask_en_vi)
                    : type == 1 ? context.getString(R.string.practice_ask_vi_en)
                    : context.getString(q.listenEnglish
                    ? R.string.practice_ask_listen_en : R.string.practice_ask_listen_vi);
            if (type == 3) item.audio = word.english;
        }
        return item;
    }

    boolean canBuildChoiceQuestionForEveryWord(
            int type, List<VocabularyStore.Word> pool) {
        for (VocabularyStore.Word word : pool) {
            PracticeQuestion question = PracticeQuestion.create(
                    PracticeQuestion.Type.values()[type], word, pool, store, new Random());
            if (question.options.size() < 2) return false;
        }
        return true;
    }

    boolean canBuildMatchingQuestionForEveryWord(List<VocabularyStore.Word> pool) {
        for (VocabularyStore.Word word : pool) {
            boolean hasPair = false;
            String english = PracticeQuestion.normalize(word.english);
            String meaning = PracticeQuestion.normalize(word.summary());
            for (VocabularyStore.Word other : pool) {
                if (word.id.equals(other.id)) continue;
                if (!english.equals(PracticeQuestion.normalize(other.english))
                        && !meaning.equals(PracticeQuestion.normalize(other.summary()))) {
                    hasPair = true;
                    break;
                }
            }
            if (!hasPair) return false;
        }
        return true;
    }

}
