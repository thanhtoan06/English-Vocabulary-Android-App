package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import com.example.englishvocabularyapp.R;
import java.util.List;

final class RecentStudy {
    private RecentStudy() {}

    static String title(UserHomeActivity activity, VocabularyStore vocabularyStore,
            List<VocabularyStore.Word> recent) {
        String sourceType = vocabularyStore.lastSourceType();
        String sourceName = vocabularyStore.lastSourceName();
        if (VocabularyStore.SOURCE_DECK.equals(sourceType) && !sourceName.isEmpty()) {
            return sourceName;
        }
        if (VocabularyStore.SOURCE_TOPIC.equals(sourceType) && !sourceName.isEmpty()) {
            return sourceName;
        }
        if (VocabularyStore.SOURCE_FAVORITES.equals(sourceType)) {
            return activity.getString(R.string.vocabulary_source_favorites);
        }
        if (VocabularyStore.SOURCE_DAILY.equals(sourceType)) {
            return activity.getString(R.string.vocabulary_source_daily);
        }
        if (VocabularyStore.SOURCE_LIBRARY.equals(sourceType)) {
            return activity.getString(R.string.vocabulary_source_library);
        }
        String sharedTopic = findSharedTopic(recent);
        if (!sharedTopic.isEmpty()) {
            return sharedTopic;
        }
        return activity.getString(R.string.continue_learning);
    }

    private static String findSharedTopic(List<VocabularyStore.Word> recent) {
        String shared = "";
        for (VocabularyStore.Word word : recent) {
            if (word.topic == null || word.topic.isEmpty()) return "";
            if (shared.isEmpty()) {
                shared = word.topic;
            } else if (!shared.equals(word.topic)) {
                return "";
            }
        }
        return shared;
    }

    static void open(UserHomeActivity activity, VocabularyStore vocabularyStore) {
        if (vocabularyStore == null) {
            TabNavigation.open(activity, StudyActivity.class);
            return;
        }
        List<VocabularyStore.Word> recent = vocabularyStore.lastWords();
        if (recent.isEmpty()) {
            TabNavigation.open(activity, StudyActivity.class);
            return;
        }
        String sourceType = vocabularyStore.lastSourceType();
        String sourceName = vocabularyStore.lastSourceName();
        if (VocabularyStore.SOURCE_DECK.equals(sourceType)
                && !sourceName.isEmpty()
                && vocabularyStore.decks().contains(sourceName)) {
            activity.startActivity(VocabularyDeckActivity.intent(activity, sourceName));
            return;
        }
        if (VocabularyStore.SOURCE_TOPIC.equals(sourceType) && !sourceName.isEmpty()) {
            activity.startActivity(TopicsActivity.intentForTopic(activity, sourceName));
            return;
        }
        if (VocabularyStore.SOURCE_FAVORITES.equals(sourceType)) {
            activity.startActivity(new Intent(activity, FavoritesActivity.class));
            return;
        }
        if (VocabularyStore.SOURCE_DAILY.equals(sourceType)) {
            activity.startActivity(DailyVocabularyActivity.intent(activity));
            return;
        }
        String sharedTopic = findSharedTopic(recent);
        if (!sharedTopic.isEmpty()) {
            activity.startActivity(TopicsActivity.intentForTopic(activity, sharedTopic));
            return;
        }
        int index = Math.min(vocabularyStore.lastIndex(), recent.size() - 1);
        VocabularyStore.Word currentWord = recent.get(index);
        if (currentWord.topic != null && !currentWord.topic.isEmpty()) {
            activity.startActivity(TopicsActivity.intentForTopic(activity, currentWord.topic));
            return;
        }
        TabNavigation.open(activity, StudyActivity.class);
    }
}
