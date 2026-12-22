package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class PracticeMatchRounds {
    private PracticeMatchRounds() {}

    private static final int PAIRS_PER_ROUND = 5;

    static void build(List<Word> sessionWords, List<List<Word>> rounds) {
        rounds.clear();
        List<Word> pending = new ArrayList<>(sessionWords);
        while (!pending.isEmpty()) {
            List<Word> currentRound = new ArrayList<>();
            List<Word> deferred = new ArrayList<>();
            Set<String> meanings = new HashSet<>();
            Set<String> englishWords = new HashSet<>();
            for (Word word : pending) {
                String meaning = PracticeQuestion.normalize(word.summary());
                String english = PracticeQuestion.normalize(word.english);
                if (currentRound.size() < PAIRS_PER_ROUND
                        && !meanings.contains(meaning) && !englishWords.contains(english)) {
                    currentRound.add(word);
                    meanings.add(meaning);
                    englishWords.add(english);
                } else {
                    deferred.add(word);
                }
            }
            rounds.add(currentRound);
            pending = deferred;
        }
        if (rounds.size() > 1 && rounds.get(rounds.size() - 1).size() == 1) {
            List<Word> lastRound = rounds.get(rounds.size() - 1);
            List<Word> previousRound = rounds.get(rounds.size() - 2);
            String lastMeaning = PracticeQuestion.normalize(lastRound.get(0).summary());
            String lastEnglish = PracticeQuestion.normalize(lastRound.get(0).english);
            for (int i = previousRound.size() - 1; i >= 0; i--) {
                Word candidate = previousRound.get(i);
                if (!lastMeaning.equals(PracticeQuestion.normalize(candidate.summary()))
                        && !lastEnglish.equals(PracticeQuestion.normalize(candidate.english))) {
                    lastRound.add(previousRound.remove(i));
                    break;
                }
            }
        }
    }
}
