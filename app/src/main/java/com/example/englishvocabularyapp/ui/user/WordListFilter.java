package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.databinding.IncludeWordFiltersBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.StudyStatus;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class WordListFilter {
    private final Context context;
    private final IncludeWordFiltersBinding binding;
    private final Runnable onChanged;
    private final List<String> topicOptions = new ArrayList<>();
    private String selectedTopic;
    private boolean updatingTopics;

    WordListFilter(Context context, IncludeWordFiltersBinding binding, Runnable onChanged) {
        this.context = context;
        this.binding = binding;
        this.onChanged = onChanged;
        binding.filterSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                onChanged.run();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.filterStatusGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                onChanged.run();
            }
        });
        binding.filterTopicSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (updatingTopics) return;
                String next = position <= 0 || position >= topicOptions.size()
                        ? null : topicOptions.get(position);
                if (next == null ? selectedTopic != null : !next.equals(selectedTopic)) {
                    selectedTopic = next;
                    onChanged.run();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    void bind(List<Word> sourceWords, boolean allowStatusFilter, boolean allowTopicFilter) {
        boolean hasWords = sourceWords != null && !sourceWords.isEmpty();
        binding.getRoot().setVisibility(hasWords ? View.VISIBLE : View.GONE);
        if (!hasWords) {
            selectedTopic = null;
            return;
        }
        binding.filterStatusScroll.setVisibility(allowStatusFilter ? View.VISIBLE : View.GONE);

        if (!allowTopicFilter) {
            binding.filterTopicContainer.setVisibility(View.GONE);
            selectedTopic = null;
            return;
        }

        Set<String> topics = new LinkedHashSet<>();
        for (Word word : sourceWords) {
            if (word.topic != null && !word.topic.trim().isEmpty()) {
                topics.add(word.topic.trim());
            }
        }
        if (topics.size() <= 1) {
            binding.filterTopicContainer.setVisibility(View.GONE);
            selectedTopic = null;
            return;
        }

        List<String> sorted = new ArrayList<>(topics);
        Collator collator = Collator.getInstance(new Locale("vi"));
        sorted.sort(collator::compare);

        List<String> nextOptions = new ArrayList<>();
        nextOptions.add(context.getString(R.string.catalog_all_topics));
        nextOptions.addAll(sorted);

        if (selectedTopic != null && !sorted.contains(selectedTopic)) {
            selectedTopic = null;
        }

        if (!nextOptions.equals(topicOptions)) {
            topicOptions.clear();
            topicOptions.addAll(nextOptions);
            updatingTopics = true;
            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    context, android.R.layout.simple_spinner_item, topicOptions);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            binding.filterTopicSpinner.setAdapter(adapter);
            int selection = selectedTopic == null ? 0 : topicOptions.indexOf(selectedTopic);
            binding.filterTopicSpinner.setSelection(Math.max(0, selection), false);
            updatingTopics = false;
        }
        binding.filterTopicContainer.setVisibility(View.VISIBLE);
    }

    boolean isActive() {
        CharSequence text = binding.filterSearch.getText();
        boolean hasQuery = text != null && !text.toString().trim().isEmpty();
        boolean hasStatus = binding.filterStatusScroll.getVisibility() == View.VISIBLE
                && binding.filterStatusGroup.getCheckedButtonId() != R.id.filterAll;
        boolean hasTopic = selectedTopic != null;
        return hasQuery || hasStatus || hasTopic;
    }

    List<Word> apply(List<Word> sourceWords, VocabularyStore store) {
        if (sourceWords == null || sourceWords.isEmpty()) {
            return new ArrayList<>();
        }
        CharSequence rawQuery = binding.filterSearch.getText();
        String query = LearningCatalog.searchKey(rawQuery == null ? "" : rawQuery.toString());
        int statusButton = binding.filterStatusScroll.getVisibility() == View.VISIBLE
                ? binding.filterStatusGroup.getCheckedButtonId() : R.id.filterAll;

        List<Word> result = new ArrayList<>();
        for (Word word : sourceWords) {
            if (selectedTopic != null && !selectedTopic.equals(word.topic.trim())) {
                continue;
            }
            if (store != null && statusButton != R.id.filterAll) {
                StudyStatus status = store.studyStatus(word);
                if (statusButton == R.id.filterNew && status != StudyStatus.NOT_STUDIED) continue;
                if (statusButton == R.id.filterLearning && status != StudyStatus.LEARNING) continue;
                if (statusButton == R.id.filterMastered && status != StudyStatus.MASTERED) continue;
            }
            if (!query.isEmpty()) {
                String haystack = LearningCatalog.searchKey(word.english + " " + word.meaning);
                if (!haystack.contains(query)) continue;
            }
            result.add(word);
        }
        return result;
    }

    void reset() {
        selectedTopic = null;
        if (binding.filterSearch.getText() != null && binding.filterSearch.getText().length() > 0) {
            binding.filterSearch.setText("");
        }
        binding.filterStatusGroup.check(R.id.filterAll);
    }
}
