package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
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

public class VocabularyDeckActivity extends AppCompatActivity {
    private static final String EXTRA_DECK_NAME = "deck_name";

    private ActivityVocabularyDeckBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private String deckName;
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
        List<Word> words = store.savedWords(key);
        String description = store.deckDescription(deckName);
        binding.tvTitle.setText(deckName);
        binding.tvDescription.setText(description.isEmpty() ? getString(
                R.string.total_words, words.size()) : getString(
                R.string.vocabulary_deck_description_and_count, description, words.size()));
        binding.btnFlashcards.setEnabled(!words.isEmpty());
        binding.btnPractice.setEnabled(!words.isEmpty());
        binding.listWords.setAdapter(new VocabularyWordAdapter(this, words, store,
                position -> openWord(words.get(position)),
                this::openWord));
    }

    private void openWord(Word word) {
        startActivity(VocabularyWordDetailActivity.intent(
                this, word.id, VocabularyStore.deckKey(deckName)));
    }

    private void openFlashcards() {
        List<Word> words = store.savedWords(VocabularyStore.deckKey(deckName));
        if (words.isEmpty()) return;
        int nextWord = store.firstUnstudiedIndex(words);
        store.startSession(words, nextWord < 0 ? 0 : nextWord);
        startActivity(new Intent(this, FlashcardActivity.class));
    }

    private void openPractice() {
        List<Word> words = store.savedWords(VocabularyStore.deckKey(deckName));
        if (words.isEmpty()) return;
        store.setPracticeWords(words);
        startActivity(PracticeActivity.forSelectedVocabulary(this));
    }

    private void showManageOptions() {
        String[] options = {
                getString(R.string.vocabulary_deck_edit_title),
                getString(R.string.vocabulary_csv_title),
                getString(R.string.vocabulary_deck_delete_title)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.vocabulary_deck_manage_title)
                .setItems(options, (dialog, position) -> {
                    if (position == 0) {
                        editDeck();
                    } else if (position == 1) {
                        csvLauncher.launch(VocabularyCsvActivity.intent(this, deckName));
                    } else {
                        confirmDelete();
                    }
                })
                .setNegativeButton(R.string.catalog_cancel, null)
                .show();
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
