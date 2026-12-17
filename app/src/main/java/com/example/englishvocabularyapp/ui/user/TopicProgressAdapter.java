package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ItemTopicProgressBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import java.util.List;
import java.util.Map;

final class TopicProgressAdapter extends ArrayAdapter<String> {
    private final LayoutInflater inflater;
    private final Map<String, List<Word>> wordsByTopic;
    private final VocabularyStore store;

    TopicProgressAdapter(Context context, List<String> topics,
            Map<String, List<Word>> wordsByTopic, VocabularyStore store) {
        super(context, R.layout.item_topic_progress, topics);
        this.inflater = LayoutInflater.from(context);
        this.wordsByTopic = wordsByTopic;
        this.store = store;
    }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
        ItemTopicProgressBinding row = recycled == null
                ? ItemTopicProgressBinding.inflate(inflater, parent, false)
                : ItemTopicProgressBinding.bind(recycled);
        String topic = getItem(position);
        List<Word> words = wordsByTopic.get(topic);
        int studied = 0;
        int mastered = 0;
        if (store != null) {
            for (Word word : words) {
                if (store.hasStudied(word)) {
                    studied++;
                    if (store.mastered(word)) mastered++;
                }
            }
        }
        row.tvTopicLabel.setText(topic);
        row.tvTopicProgress.setText(getContext().getString(
                R.string.topics_progress_summary, studied, words.size(), mastered));
        row.progressTopic.setMax(words.size());
        row.progressTopic.setProgressCompat(studied, recycled == null);
        return row.getRoot();
    }
}
