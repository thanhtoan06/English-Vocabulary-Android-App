package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyDeckBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;
import java.util.ArrayList;
import java.io.IOException;
import androidx.appcompat.app.AlertDialog;

public class VocabularyDeckActivity extends AppCompatActivity {
    private static final String EXTRA_DECK_NAME = "deck_name";

    private ActivityVocabularyDeckBinding binding;
    private VocabularyStore store;
    private VocabularyWordAdapter wordAdapter;
    private WordListFilter wordFilter;
    private List<Word> allWords;
    private ListenerRegistration catalogWatch;
    private String deckName;
    private boolean sortByDue;
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    private final ActivityResultLauncher<Intent> deckEditorLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String savedName = result.getData().getStringExtra(
                            VocabularyDeckEditorActivity.EXTRA_SAVED_NAME);
                    if (savedName != null) deckName = savedName;
                    dataChanged.run();
                }
            });
    private final ActivityResultLauncher<Intent> csvLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (store != null) dataChanged.run();
            });

    static Intent intent(Context context, String deckName) {
        return new Intent(context, VocabularyDeckActivity.class)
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
        sortByDue = state != null && state.getBoolean("sort_by_due");
        deckName = getIntent().getStringExtra(EXTRA_DECK_NAME);
        if (deckName == null || !store.decks().contains(deckName)) {
            finish();
            return;
        }

        binding = ActivityVocabularyDeckBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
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
        binding.btnChooseWords.setOnClickListener(view ->
                startActivity(VocabularyWordPickerActivity.intent(this, deckName)));
        binding.btnAddWord.setOnClickListener(view -> startActivity(
                VocabularyWordEditorActivity.intent(this, VocabularyStore.deckKey(deckName), null)));
        binding.btnFlashcards.setOnClickListener(view -> openFlashcards());
        binding.btnPractice.setOnClickListener(view -> openPractice());
        binding.btnManage.setOnClickListener(view -> showManageOptions());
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
        if (!store.decks().contains(deckName)) {
            Toast.makeText(this, R.string.vocabulary_deck_missing, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        String key = VocabularyStore.deckKey(deckName);
        allWords = store.savedWords(key);
        String description = store.deckDescription(deckName);
        binding.tvTitle.setText(deckName);
        binding.tvDescription.setText(description.isEmpty() ? getString(
                R.string.total_words, allWords.size()) : getString(
                R.string.vocabulary_deck_description_and_count, description, allWords.size()));
        wordFilter.bind(allWords, true, true);
        applyWordFilter();
    }

    private void applyWordFilter() {
        List<Word> words = visibleWords();
        binding.btnFlashcards.setEnabled(!words.isEmpty());
        binding.btnPractice.setEnabled(!words.isEmpty());
        if (wordAdapter != null) wordAdapter.close();
        wordAdapter = new VocabularyWordAdapter(this, words, store,
                position -> openWord(words.get(position)),
                this::openWord,
                this::editWord,
                this::confirmRemoveWord);
        binding.listWords.setAdapter(wordAdapter);
    }

    private List<Word> visibleWords() {
        List<Word> filtered = wordFilter.apply(allWords, store);
        return sortByDue ? DeckWordTools.byDue(filtered, store::dueDay) : filtered;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("sort_by_due", sortByDue);
        super.onSaveInstanceState(state);
    }

    private void chooseSort() {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.deck_sort_words)
                .setSingleChoiceItems(new String[]{getString(R.string.deck_sort_default),
                        getString(R.string.deck_sort_due)}, sortByDue ? 1 : 0, (dialog, which) -> {
                    sortByDue = which == 1;
                    applyWordFilter();
                    dialog.dismiss();
                }).setNegativeButton(R.string.catalog_cancel, null).show();
    }

    private void chooseCopyWords() {
        List<Word> candidates = new ArrayList<>(visibleWords());
        if (candidates.isEmpty()) return;
        String[] labels = new String[candidates.size()];
        boolean[] checked = new boolean[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            Word word = candidates.get(i);
            labels[i] = word.english + " · " + word.meaning;
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.deck_copy_select)
                .setMultiChoiceItems(labels, checked, (shown, which, selected) -> checked[which] = selected)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.deck_copy_confirm, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            List<Word> selected = new ArrayList<>();
            for (int i = 0; i < checked.length; i++) if (checked[i]) selected.add(candidates.get(i));
            if (selected.isEmpty()) {
                Toast.makeText(this, R.string.deck_copy_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            chooseCopyTarget(selected);
        });
    }

    private void chooseCopyTarget(List<Word> selected) {
        List<String> targets = new ArrayList<>(store.decks());
        targets.remove(deckName);
        if (targets.isEmpty()) {
            Toast.makeText(this, R.string.deck_copy_no_target, Toast.LENGTH_LONG).show();
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.deck_copy_target)
                .setItems(targets.toArray(new String[0]), (dialog, which) -> {
                    try {
                        int added = store.copyWordsToDeck(deckName, targets.get(which), selected);
                        Toast.makeText(this, getString(R.string.deck_copy_result,
                                added, selected.size() - added), Toast.LENGTH_LONG).show();
                    } catch (IOException error) {
                        Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }).setNegativeButton(R.string.catalog_cancel, null).show();
    }

    @Override
    protected void onDestroy() {
        if (wordAdapter != null) wordAdapter.close();
        super.onDestroy();
    }

    private void editWord(Word word) {
        startActivity(VocabularyWordEditorActivity.intent(
                this, VocabularyStore.deckKey(deckName), word));
    }

    private void confirmRemoveWord(Word word) {
        String key = VocabularyStore.deckKey(deckName);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.vocabulary_remove_word_title)
                .setMessage(getString(R.string.vocabulary_remove_word_message, word.english))
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete, (dialog, which) -> {
                    store.setSaved(key, word, false);
                    render();
                })
                .show();
    }

    private void openWord(Word word) {
        startActivity(VocabularyWordDetailActivity.intent(
                this, word.id, VocabularyStore.deckKey(deckName)));
    }

    private void openFlashcards() {
        List<Word> words = visibleWords();
        FlashcardSessionLauncher.launch(this, store, words, VocabularyStore.SOURCE_DECK, deckName);
    }

    private void openPractice() {
        List<Word> words = visibleWords();
        if (words.isEmpty()) return;
        store.setPracticeWords(words);
        startActivity(PracticeModesActivity.forSelectedVocabulary(this));
    }

    private void showManageOptions() {
        android.view.View content = getLayoutInflater().inflate(R.layout.dialog_deck_manage, null);
        ((TextView) content.findViewById(R.id.deckManageSubtitle)).setText(deckName);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.deckManageEdit).setOnClickListener(view -> {
            dialog.dismiss();
            editDeck();
        });
        content.findViewById(R.id.deckManageCsv).setOnClickListener(view -> {
            dialog.dismiss();
            csvLauncher.launch(VocabularyCsvActivity.intent(this, deckName));
        });
        content.findViewById(R.id.deckManageCopy).setOnClickListener(view -> {
            dialog.dismiss();
            chooseCopyWords();
        });
        content.findViewById(R.id.deckManageSort).setOnClickListener(view -> {
            dialog.dismiss();
            chooseSort();
        });
        content.findViewById(R.id.deckManageDelete).setOnClickListener(view -> {
            dialog.dismiss();
            confirmDelete();
        });
        content.findViewById(R.id.deckManageCancel).setOnClickListener(view -> dialog.dismiss());
        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
                int horizontalMargin = Math.round(20 * getResources().getDisplayMetrics().density);
                int width = getResources().getDisplayMetrics().widthPixels - horizontalMargin * 2;
                dialog.getWindow().setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        dialog.show();
    }

    private void editDeck() {
        deckEditorLauncher.launch(VocabularyDeckEditorActivity.intent(
                this, deckName, store.deckFolder(deckName), true));
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.vocabulary_deck_delete_title)
                .setMessage(getString(R.string.vocabulary_deck_delete_message, deckName))
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete, (dialog, which) -> {
                    store.deleteDeck(deckName);
                    finish();
                })
                .show();
    }
}
