package com.example.englishvocabularyapp.ui.user;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityTopicsBinding;
import com.example.englishvocabularyapp.databinding.ItemTopicProgressBinding;
import com.example.englishvocabularyapp.databinding.ItemVocabularyWordBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TopicsActivity extends AppCompatActivity {

    private static final String STATE_TOPIC = "selected_topic";

    private ActivityTopicsBinding binding;
    private String selectedTopic;

    private final Map<String, List<Word>> wordsByTopic = new LinkedHashMap<>();
    private VocabularyStore store;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityTopicsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets();

        binding.listTopics.setEmptyView(binding.tvEmpty);
        binding.btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (selectedTopic == null) {
                    finish();
                } else {
                    showTopics();
                }
            }
        });

        selectedTopic = savedInstanceState == null ? null : savedInstanceState.getString(STATE_TOPIC);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshTopics();
        CatalogRepository.refresh(this, this::refreshTopics);
    }

    private void refreshTopics() {
        wordsByTopic.clear();
        store = FirebaseManager.getInstance().getCurrentUid() == null
                ? null : new VocabularyStore(this);
        List<Word> words = store == null ? VocabularyStore.readWords(this) : store.words;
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
        binding.tvTitle.setText(R.string.topics_title);
        List<String> topics = new ArrayList<>(wordsByTopic.keySet());
        binding.btnTopicFlashcards.setVisibility(View.GONE);
        binding.btnTopicPractice.setVisibility(View.GONE);
        binding.listTopics.setAdapter(new ArrayAdapter<String>(this, R.layout.item_topic_progress, topics) {
            @Override
            public View getView(int position, View oldView, ViewGroup parent) {
                ItemTopicProgressBinding row = oldView == null
                        ? ItemTopicProgressBinding.inflate(getLayoutInflater(), parent, false)
                        : ItemTopicProgressBinding.bind(oldView);
                String topic = topics.get(position);
                List<Word> words = wordsByTopic.get(topic);
                int studied = 0;
                if (store != null) {
                    for (Word word : words) {
                        if (store.hasStudied(word)) {
                            studied++;
                        }
                    }
                }
                row.tvTopicLabel.setText(topic);
                row.tvTopicProgress.setText("Đã đánh giá " + studied + " / " + words.size() + " từ");
                row.progressTopic.setMax(words.size());
                row.progressTopic.setProgressCompat(studied, oldView == null);
                return row.getRoot();
            }
        });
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
        List<Word> words = wordsByTopic.get(topic);
        List<String> lines = new ArrayList<>();
        for (Word word : words) {
            lines.add(getString(R.string.topics_word_row, word.english, word.meaning));
        }
        binding.listTopics.setAdapter(new ArrayAdapter<String>(this, R.layout.item_vocabulary_word, lines) {
            @Override
            public View getView(int position, View oldView, ViewGroup parent) {
                ItemVocabularyWordBinding row = oldView == null
                        ? ItemVocabularyWordBinding.inflate(getLayoutInflater(), parent, false)
                        : ItemVocabularyWordBinding.bind(oldView);
                row.tvWord.setText(lines.get(position));
                row.btnDetails.setOnClickListener(view -> openWordDetails(words.get(position)));
                return row.getRoot();
            }
        });
        binding.btnTopicFlashcards.setVisibility(store == null ? View.GONE : View.VISIBLE);
        binding.btnTopicPractice.setVisibility(store == null ? View.GONE : View.VISIBLE);
        binding.btnTopicPractice.setOnClickListener(view -> {
            store.setPracticeWords(words);
            startActivity(PracticeActivity.forSelectedVocabulary(this));
        });
        binding.btnTopicFlashcards.setOnClickListener(view -> startActivity(VocabularyActivity.forTopic(this, topic)));
        binding.listTopics.setOnItemClickListener((parent, view, position, id) ->
                openWordDetails(words.get(position)));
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
