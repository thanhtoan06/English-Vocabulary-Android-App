package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.databinding.ActivityTopicsBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TopicsActivity extends AppCompatActivity {

    private static final String STATE_TOPIC = "selected_topic";
    private static final String EXTRA_TOPIC = "selected_topic";
    private static final String EXTRA_SEARCH_ALL = "search_all_words";

    static Intent intentForTopic(android.content.Context context, String topic) {
        return new Intent(context, TopicsActivity.class).putExtra(EXTRA_TOPIC, topic);
    }

    static Intent searchIntent(Context context) {
        return new Intent(context, TopicsActivity.class).putExtra(EXTRA_SEARCH_ALL, true);
    }

    private ActivityTopicsBinding binding;
    private String selectedTopic;
    private boolean searchAll;
    private List<Word> searchWords;
    private VocabularyWordAdapter wordAdapter;

    private final Map<String, List<Word>> wordsByTopic = new LinkedHashMap<>();
    private VocabularyStore store;
    private WordListFilter wordFilter;
    private com.google.firebase.firestore.ListenerRegistration catalogWatch;
    private final Runnable changed = this::refreshTopics;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityTopicsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets();

        searchAll = getIntent().getBooleanExtra(EXTRA_SEARCH_ALL, false);
        if (searchAll) {
            binding.tvTitle.setText(R.string.study_search_title);
            binding.tvTopicsEmptyMessage.setText(R.string.study_search_empty);
            binding.btnManageLibraryDecks.setVisibility(View.GONE);
            binding.topicSearchBox.setVisibility(View.GONE);
        }
        binding.listTopics.setEmptyView(binding.tvEmpty);
        wordFilter = new WordListFilter(this, binding.wordFilters, this::applyTopicWordFilter);
        binding.topicSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!searchAll && selectedTopic == null) showTopics();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        binding.btnManageLibraryDecks.setOnClickListener(v ->
                startActivity(VocabularyDecksActivity.intent(this)));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (searchAll || selectedTopic == null) {
                    finish();
                } else {
                    showTopics();
                }
            }
        });

        selectedTopic = savedInstanceState == null
                ? getIntent().getStringExtra(EXTRA_TOPIC)
                : savedInstanceState.getString(STATE_TOPIC);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshTopics();
        if (store != null) store.data.observe(changed);
        catalogWatch = CatalogRepository.watch(this, this::refreshTopics);
    }

    @Override
    protected void onPause() {
        if (store != null) store.data.remove(changed);
        if (catalogWatch != null) catalogWatch.remove();
        closeWordAdapter();
        super.onPause();
    }

    private void refreshTopics() {
        wordsByTopic.clear();
        store = FirebaseManager.getInstance().getCurrentUid() == null
                ? null : new VocabularyStore(this);
        List<Word> words = store == null ? VocabularyStore.readWords() : store.allWords();
        if (searchAll) {
            searchWords = words;
            wordFilter.bind(words, store != null, true);
            applyTopicWordFilter();
            return;
        }
        for (Word word : words) {
            wordsByTopic.computeIfAbsent(word.topic, key -> new ArrayList<>()).add(word);
        }
        if (selectedTopic != null && wordsByTopic.containsKey(selectedTopic)) {
            showWords(selectedTopic);
        } else {
            showTopics();
        }
    }

    private void applySystemBarInsets() {
        WindowInsetsControllerCompat controller =
                new WindowInsetsControllerCompat(getWindow(), binding.getRoot());
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.headerBar.setPadding(
                    binding.headerBar.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.headerBar.getPaddingRight(),
                    binding.headerBar.getPaddingBottom()
            );
            return insets;
        });
    }

    private void showTopics() {
        if (selectedTopic != null) {
            animateTopicChange();
        }
        selectedTopic = null;
        binding.tvTitle.setText(R.string.user_vocabulary_library);
        binding.btnManageLibraryDecks.setVisibility(store == null ? View.GONE : View.VISIBLE);
        binding.topicSearchBox.setVisibility(wordsByTopic.isEmpty() ? View.GONE : View.VISIBLE);
        binding.wordFilters.getRoot().setVisibility(View.GONE);
        wordFilter.reset();
        String query = LearningCatalog.searchKey(
                binding.topicSearch.getText() == null ? "" : binding.topicSearch.getText().toString());
        List<String> topics = new ArrayList<>();
        for (String topic : wordsByTopic.keySet()) {
            if (query.isEmpty() || LearningCatalog.searchKey(topic).contains(query)) {
                topics.add(topic);
            }
        }
        binding.btnTopicFlashcards.setVisibility(View.GONE);
        binding.btnTopicPractice.setVisibility(View.GONE);
        closeWordAdapter();
        binding.listTopics.setAdapter(new TopicProgressAdapter(this, topics, wordsByTopic, store));
        binding.listTopics.setOnItemClickListener((parent, view, position, id) ->
                showWords(topics.get(position)));
    }

    private void animateTopicChange() {
        binding.listTopics.setAlpha(0.35f);
        binding.listTopics.animate().alpha(1f).setDuration(180).start();
    }

    private void showWords(String topic) {
        if (!topic.equals(selectedTopic)) {
            animateTopicChange();
        }
        selectedTopic = topic;
        binding.tvTitle.setText(topic);
        binding.btnManageLibraryDecks.setVisibility(View.GONE);
        binding.topicSearchBox.setVisibility(View.GONE);
        List<Word> words = wordsByTopic.get(topic);
        wordFilter.bind(words, store != null, false);
        applyTopicWordFilter();
    }

    private void applyTopicWordFilter() {
        if (searchAll ? searchWords == null : selectedTopic == null) return;
        List<Word> source = searchAll ? searchWords : wordsByTopic.get(selectedTopic);
        List<Word> words = wordFilter.apply(source, store);
        closeWordAdapter();
        wordAdapter = new VocabularyWordAdapter(this, words, store,
                position -> openWordDetails(words.get(position)), this::openWordDetails);
        binding.listTopics.setAdapter(wordAdapter);
        boolean canStudy = store != null && !words.isEmpty();
        binding.btnTopicFlashcards.setVisibility(canStudy ? View.VISIBLE : View.GONE);
        binding.btnTopicPractice.setVisibility(canStudy && !searchAll ? View.VISIBLE : View.GONE);
        binding.btnTopicPractice.setOnClickListener(view -> {
            store.setPracticeWords(words);
            startActivity(PracticeModesActivity.forSelectedVocabulary(this));
        });
        binding.btnTopicFlashcards.setOnClickListener(view -> openTopicFlashcards(words));
        binding.listTopics.setOnItemClickListener((parent, view, position, id) ->
                openWordDetails(words.get(position)));
    }

    private void openTopicFlashcards(List<Word> words) {
        if (searchAll) {
            FlashcardSessionLauncher.launch(this, store, words);
        } else {
            FlashcardSessionLauncher.launch(this, store, words, VocabularyStore.SOURCE_TOPIC, selectedTopic);
        }
    }

    private void closeWordAdapter() {
        if (wordAdapter != null) {
            wordAdapter.close();
            wordAdapter = null;
        }
    }

    private void openWordDetails(Word word) {
        startActivity(VocabularyWordDetailActivity.intent(this, word.id));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TOPIC, selectedTopic);
    }
}
