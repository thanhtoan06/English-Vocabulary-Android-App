package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyWordPickerBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class VocabularyWordPickerActivity extends AppCompatActivity {
    private static final String EXTRA_DECK_NAME = "deck_name";

    private ActivityVocabularyWordPickerBinding binding;
    private VocabularyStore store;
    private WordListFilter wordFilter;
    private List<Word> allWords;
    private ListenerRegistration catalogWatch;
    private String deckKey;
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    static Intent intent(Context context, String deckName) {
        return new Intent(context, VocabularyWordPickerActivity.class)
                .putExtra(EXTRA_DECK_NAME, deckName);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        String deckName = getIntent().getStringExtra(EXTRA_DECK_NAME);
        if (deckName == null || !store.decks().contains(deckName)) {
            finish();
            return;
        }
        deckKey = VocabularyStore.deckKey(deckName);

        binding = ActivityVocabularyWordPickerBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(), binding.header.getPaddingBottom());
            return insets;
        });
        binding.listWords.setEmptyView(binding.emptyMessage);
        binding.btnBack.setOnClickListener(view -> finish());
        binding.btnDone.setOnClickListener(view -> finish());
        wordFilter = new WordListFilter(this, binding.wordFilters, this::applyWordFilter);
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

    private void render() {
        if (binding == null || isFinishing()) return;
        allWords = store.allWords();
        wordFilter.bind(allWords, true, true);
        applyWordFilter();
    }

    private void applyWordFilter() {
        if (binding == null || isFinishing() || allWords == null) return;
        List<Word> words = wordFilter.apply(allWords, store);
        Set<String> selected = new HashSet<>();
        for (Word word : store.savedWords(deckKey)) selected.add(word.id);

        List<Boolean> selectedWords = new ArrayList<>();
        for (Word word : words) {
            selectedWords.add(selected.contains(word.id));
        }
        binding.listWords.setAdapter(new VocabularyWordAdapter(this, words, selectedWords, store,
                position -> toggleWord(words.get(position)),
                word -> startActivity(VocabularyWordDetailActivity.intent(this, word.id))));
        binding.tvDescription.setText(getString(
                R.string.vocabulary_word_picker_description, selected.size()));
    }

    private void toggleWord(Word word) {
        store.setSaved(deckKey, word, !store.isSaved(deckKey, word));
        int first = binding.listWords.getFirstVisiblePosition();
        View row = binding.listWords.getChildAt(0);
        int top = row == null ? 0 : row.getTop();
        render();
        binding.listWords.setSelectionFromTop(first, top);
    }
}
