package com.example.englishvocabularyapp.ui.user;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

final class SangExamPolicy {
    static final int CHOICE_EN_VI = 0;
    static final int CHOICE_VI_EN = 1;
    static final int WRITE_WORD = 2;

    private SangExamPolicy() {}

    static int minutesFor(int questions) {
        if (questions < 1) return 0;
        int groupsAfterFirstTen = (questions - 1) / 10;
        return groupsAfterFirstTen == 0 ? 5 : groupsAfterFirstTen * 10;
    }

    static boolean celebrates(int correct, int total) {
        return total > 0 && (long) correct * 100 >= (long) total * 80;
    }

    static boolean passes(int percent, int threshold) {
        int safeThreshold = threshold < 1 ? 80 : Math.min(threshold, 100);
        return percent >= safeThreshold;
    }

    static List<Integer> randomCheckTypes(int count, Random random) {
        List<Integer> types = new ArrayList<>();
        for (int i = 1; i < count; i += 2) {
            types.add(random.nextBoolean() ? CHOICE_EN_VI : CHOICE_VI_EN);
            types.add(WRITE_WORD);
        }
        if (count % 2 == 1) types.add(random.nextInt(3));
        Collections.shuffle(types, random);
        return types;
    }
}
