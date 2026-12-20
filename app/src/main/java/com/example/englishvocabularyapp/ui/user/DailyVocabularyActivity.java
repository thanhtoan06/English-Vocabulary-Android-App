package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityDailyVocabularyBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

public class DailyVocabularyActivity extends AppCompatActivity {
    private ActivityDailyVocabularyBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private List<Word> allWords;
    private List<Word> words;
    private VocabularyWordAdapter wordAdapter;
    private WordListFilter wordFilter;
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    static Intent intent(Context context) {
        return new Intent(context, DailyVocabularyActivity.class);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        binding = ActivityDailyVocabularyBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(binding.getRoot());
        new WindowInsetsControllerCompat(getWindow(), binding.getRoot())
                .setAppearanceLightStatusBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(), binding.header.getPaddingBottom());
            return insets;
        });
        binding.btnBack.setOnClickListener(view -> finish());
        binding.content.btnPrimary.setOnClickListener(view -> openFlashcards());
        wordFilter = new WordListFilter(this, binding.content.wordFilters, this::applyFilters);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store == null || !store.data.uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        store.data.observe(dataChanged);
        dataChanged.run();
        catalogWatch = CatalogRepository.watch(this, dataChanged);
    }

    @Override
    protected void onPause() {
        if (catalogWatch != null) {
            catalogWatch.remove();
            catalogWatch = null;
        }
        if (store != null) store.data.remove(dataChanged);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (wordAdapter != null) wordAdapter.close();
        super.onDestroy();
    }

    private void render() {
        int day = store.dayIndex();
        allWords = store.dailyWords(day);
        wordFilter.bind(allWords, true, true);
        applyFilters();
    }

    private void applyFilters() {
        int day = store.dayIndex();
        words = wordFilter.apply(allWords, store);
        boolean empty = words.isEmpty();
        boolean sourceEmpty = allWords == null || allWords.isEmpty();
        binding.content.tvDescription.setText(sourceEmpty
                ? getString(R.string.vocabulary_daily_empty)
                : getString(R.string.vocabulary_daily_description, day + 1, words.size()));
        binding.content.btnPrimary.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.content.btnPrimary.setText(R.string.vocabulary_study_by_flashcard);
        binding.content.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.content.tvEmptyMessage.setText(sourceEmpty
                    ? R.string.vocabulary_daily_empty : R.string.favorites_no_matches);
        }
        binding.content.listWords.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (wordAdapter != null) wordAdapter.close();
        wordAdapter = new VocabularyWordAdapter(this, words, store,
                position -> openWordDetails(words.get(position)), this::openWordDetails,
                word -> word.topic.isEmpty() ? null
                        : new VocabularyWordAdapter.MetaBadge(word.topic, false));
        binding.content.listWords.setAdapter(wordAdapter);
        binding.content.listWords.setOnItemClickListener((parent, view, position, id) ->
                openWordDetails(words.get(position)));
    }

    private void openWordDetails(Word word) {
        startActivity(VocabularyWordDetailActivity.intent(this, word.id));
    }

    private void openFlashcards() {
        FlashcardSessionLauncher.launch(this, store, words, VocabularyStore.SOURCE_DAILY, "");
    }
}
