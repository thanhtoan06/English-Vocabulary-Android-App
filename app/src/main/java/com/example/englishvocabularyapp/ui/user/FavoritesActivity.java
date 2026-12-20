package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.databinding.ActivityFavoritesBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.example.englishvocabularyapp.utils.WordSpeaker;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

public class FavoritesActivity extends AppCompatActivity {
    private ActivityFavoritesBinding binding;
    private VocabularyStore store;
    private WordSpeaker speaker;
    private ListenerRegistration catalogWatch;
    private EditText search;
    private MaterialButtonToggleGroup statusFilter;
    private final Runnable dataChanged = () -> {
        if (store != null) {
            store.reload();
            renderFavorites();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        binding = ActivityFavoritesBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        setContentView(binding.getRoot());

        search = findViewById(R.id.savedSearch);
        statusFilter = findViewById(R.id.savedStatus);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(
                    binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(),
                    binding.header.getPaddingBottom());
            boolean searching = search.hasFocus() && insets.isVisible(WindowInsetsCompat.Type.ime());
            binding.actions.setVisibility(searching ? View.GONE : View.VISIBLE);
            return insets;
        });
        binding.btnBack.setOnClickListener(view -> finish());
        search.setOnFocusChangeListener((view, hasFocus) -> ViewCompat.requestApplyInsets(binding.getRoot()));
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) {
                renderFavorites();
            }

            @Override
            public void afterTextChanged(Editable value) {
            }
        });
        statusFilter.addOnButtonCheckedListener((group, buttonId, checked) -> {
            if (checked) renderFavorites();
        });
        binding.btnFlashcards.setOnClickListener(view -> openFlashcards());
        binding.btnPractice.setOnClickListener(view -> openPractice());
        findViewById(R.id.favoriteFilters).setVisibility(View.VISIBLE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store == null) return;
        if (!store.data.uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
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
        if (speaker != null) speaker.close();
        super.onDestroy();
    }

    private void renderFavorites() {
        if (binding == null || store == null) return;
        List<Word> saved = store.savedWords(VocabularyStore.FAVORITES);
        List<Word> matches = visibleFavorites();

        if (saved.isEmpty()) {
            binding.tvDescription.setText(R.string.favorites_empty);
        } else if (matches.isEmpty()) {
            binding.tvDescription.setText(R.string.favorites_no_matches);
        } else {
            binding.tvDescription.setText(getString(
                    R.string.favorites_count, matches.size(), saved.size()));
        }
        boolean empty = matches.isEmpty();
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.tvEmptyMessage.setText(saved.isEmpty()
                    ? R.string.favorites_empty : R.string.favorites_no_matches);
        }
        binding.listWords.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.listWords.setAdapter(new FavoriteWordsAdapter(
                this, matches, store, this::speak, this::removeFavorite,
                word -> startActivity(VocabularyWordDetailActivity.intent(this, word.id))));
        binding.listWords.setOnItemClickListener((parent, view, position, id) ->
                startActivity(VocabularyWordDetailActivity.intent(this, matches.get(position).id)));
        boolean hasMatches = !matches.isEmpty();
        binding.btnFlashcards.setVisibility(hasMatches ? View.VISIBLE : View.GONE);
        binding.btnPractice.setVisibility(hasMatches ? View.VISIBLE : View.GONE);
    }

    private void openFlashcards() {
        List<Word> matches = visibleFavorites();
        FlashcardSessionLauncher.launch(this, store, matches, VocabularyStore.SOURCE_FAVORITES, "");
    }

    private void openPractice() {
        List<Word> matches = visibleFavorites();
        if (matches.isEmpty()) return;
        store.setPracticeWords(matches);
        startActivity(PracticeModesActivity.forSelectedVocabulary(this));
    }

    private List<Word> visibleFavorites() {
        List<Word> saved = store.savedWords(VocabularyStore.FAVORITES);
        String query = LearningCatalog.searchKey(search.getText().toString().trim());
        int filter = statusFilter.getCheckedButtonId();
        List<Word> matches = new ArrayList<>();
        for (Word word : saved) {
            boolean mastered = store.mastered(word);
            boolean studied = store.hasStudied(word);
            if (filter == R.id.savedMastered && !mastered) continue;
            if (filter == R.id.savedLearning && (!studied || mastered)) continue;
            if (!LearningCatalog.searchKey(word.english + " " + word.meaning).contains(query)) continue;
            matches.add(word);
        }
        return matches;
    }

    private void removeFavorite(Word word) {
        store.setSaved(VocabularyStore.FAVORITES, word, false);
        dataChanged.run();
        Snackbar.make(binding.getRoot(), getString(R.string.favorite_removed, word.english), 4000)
                .setAction(R.string.undo_action, view -> {
                    store.setSaved(VocabularyStore.FAVORITES, word, true);
                    dataChanged.run();
                })
                .show();
    }

    private void speak(Word word) {
        if (speaker == null) speaker = new WordSpeaker(this);
        speaker.speak(word.english, false);
    }
}
