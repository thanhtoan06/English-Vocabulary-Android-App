package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityVocabularySourcesBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class VocabularySourcesActivity extends AppCompatActivity {
    private static final String EXTRA_PRACTICE = "practice";

    private ActivityVocabularySourcesBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private List<Source> sources = new ArrayList<>();
    private boolean practice;
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    static Intent intent(Context context, boolean practice) {
        return new Intent(context, VocabularySourcesActivity.class)
                .putExtra(EXTRA_PRACTICE, practice);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        practice = getIntent().getBooleanExtra(EXTRA_PRACTICE, false);
        store = new VocabularyStore(this);
        binding = ActivityVocabularySourcesBinding.inflate(getLayoutInflater());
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
        binding.tvTitle.setText(practice
                ? R.string.vocabulary_choose_practice_source
                : R.string.vocabulary_study_by_flashcard);
        binding.btnBack.setOnClickListener(view -> finish());
        binding.content.btnPrimary.setText(R.string.vocabulary_merge_sources);
        binding.content.btnPrimary.setOnClickListener(view -> showMergeDialog());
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

    private void render() {
        sources = buildSources();
        boolean empty = sources.isEmpty();
        binding.content.tvDescription.setText(empty
                ? R.string.vocabulary_sources_empty
                : R.string.vocabulary_sources_description);
        binding.content.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.content.tvEmptyMessage.setText(R.string.vocabulary_sources_empty);
        }
        binding.content.listWords.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.content.btnPrimary.setVisibility(empty ? View.GONE : View.VISIBLE);

        List<String> labels = new ArrayList<>();
        for (Source source : sources) labels.add(source.label);
        binding.content.listWords.setAdapter(
                new ArrayAdapter<>(this, R.layout.item_selectable_text, labels));
        binding.content.listWords.setOnItemClickListener((parent, view, position, id) ->
                openSource(sources.get(position).words));
    }

    private List<Source> buildSources() {
        List<Source> result = new ArrayList<>();
        addSource(result, R.string.vocabulary_source_daily,
                store.dailyWords(store.dayIndex()));
        addSource(result, R.string.vocabulary_source_library, store.allWords());
        addSource(result, R.string.vocabulary_source_favorites,
                store.savedWords(VocabularyStore.FAVORITES));
        for (String deck : store.decks()) {
            addSource(result, getString(R.string.vocabulary_source_deck, deck),
                    store.savedWords(VocabularyStore.deckKey(deck)));
        }
        Map<String, List<Word>> topics = new LinkedHashMap<>();
        for (Word word : store.words) {
            topics.computeIfAbsent(word.topic, key -> new ArrayList<>()).add(word);
        }
        for (Map.Entry<String, List<Word>> topic : topics.entrySet()) {
            addSource(result, getString(R.string.vocabulary_source_topic, topic.getKey()),
                    topic.getValue());
        }
        return result;
    }

    private void addSource(List<Source> items, int label, List<Word> words) {
        addSource(items, getString(label), words);
    }

    private void addSource(List<Source> items, String label, List<Word> words) {
        if (!words.isEmpty()) {
            items.add(new Source(label + " · " + getString(R.string.total_words, words.size()), words));
        }
    }

    private void showMergeDialog() {
        List<Source> selectionSources = new ArrayList<>(sources);
        String[] labels = new String[selectionSources.size()];
        boolean[] checked = new boolean[selectionSources.size()];
        for (int i = 0; i < selectionSources.size(); i++) {
            labels[i] = selectionSources.get(i).label;
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.vocabulary_merge_sources)
                .setMultiChoiceItems(labels, checked,
                        (shown, index, selected) -> checked[index] = selected)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.vocabulary_start, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            Map<String, Word> merged = new LinkedHashMap<>();
            for (int i = 0; i < selectionSources.size(); i++) {
                if (!checked[i]) continue;
                for (Word word : selectionSources.get(i).words) merged.putIfAbsent(word.id, word);
            }
            if (merged.isEmpty()) {
                Toast.makeText(this, R.string.vocabulary_choose_at_least_one_source,
                        Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            openSource(new ArrayList<>(merged.values()));
        });
    }

    private void openSource(List<Word> words) {
        if (practice) {
            store.setPracticeWords(words);
            startActivity(PracticeActivity.forSelectedVocabulary(this));
            finish();
            return;
        }
        store.startSession(words, 0);
        startActivity(new Intent(this, FlashcardActivity.class));
    }

    private static final class Source {
        final String label;
        final List<Word> words;

        Source(String label, List<Word> words) {
            this.label = label;
            this.words = words;
        }
    }
}
