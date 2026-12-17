package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyWordEditorBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.io.IOException;

public class VocabularyWordEditorActivity extends AppCompatActivity {
    private static final String EXTRA_DECK_KEY = "deck_key";
    private static final String EXTRA_WORD_ID = "word_id";

    private ActivityVocabularyWordEditorBinding binding;
    private VocabularyStore store;
    private String deckKey;
    private Word existing;

    static Intent intent(Context context, String deckKey, Word word) {
        Intent intent = new Intent(context, VocabularyWordEditorActivity.class)
                .putExtra(EXTRA_DECK_KEY, deckKey);
        if (word != null) intent.putExtra(EXTRA_WORD_ID, word.id);
        return intent;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        deckKey = getIntent().getStringExtra(EXTRA_DECK_KEY);
        if (deckKey == null) {
            finish();
            return;
        }
        String wordId = getIntent().getStringExtra(EXTRA_WORD_ID);
        if (wordId != null) {
            for (Word word : store.allWords()) {
                if (word.id.equals(wordId)) {
                    existing = word;
                    break;
                }
            }
            if (existing == null) {
                Toast.makeText(this, R.string.vocabulary_word_not_found, Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        }

        binding = ActivityVocabularyWordEditorBinding.inflate(getLayoutInflater());
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(binding.getRoot());
        WindowCompat.getInsetsController(getWindow(), binding.getRoot())
                .setAppearanceLightStatusBars(false);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.header.setPadding(binding.header.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.header.getPaddingRight(), binding.header.getPaddingBottom());
            return insets;
        });

        binding.tvTitle.setText(existing == null ? R.string.vocabulary_word_create_title
                : R.string.vocabulary_word_edit_title);
        binding.tvDescription.setText(R.string.vocabulary_word_editor_description);
        binding.editEnglish.setText(existing == null ? "" : existing.english);
        binding.editMeaning.setText(existing == null ? "" : WordContent.edit(existing.meaning));
        binding.editIpa.setText(existing == null ? "" : existing.ipa);
        binding.editPart.setText(existing == null ? "" : existing.partOfSpeech);
        binding.editExampleEn.setText(existing == null ? "" : WordContent.edit(existing.exampleEn));
        binding.editExampleVi.setText(existing == null ? "" : WordContent.edit(existing.exampleVi));
        binding.btnBack.setOnClickListener(view -> finish());
        binding.btnSave.setOnClickListener(view -> saveWord());
    }

    private void saveWord() {
        String english = binding.editEnglish.getText().toString().trim();
        String meaning = binding.editMeaning.getText().toString().trim();
        if (english.isEmpty() || meaning.isEmpty()) {
            (english.isEmpty() ? binding.editEnglish : binding.editMeaning)
                    .setError(getString(R.string.vocabulary_word_required));
            return;
        }
        try {
            store.savePersonalWord(deckKey, existing, english, meaning,
                    binding.editIpa.getText().toString().trim(),
                    binding.editPart.getText().toString().trim(),
                    binding.editExampleEn.getText().toString().trim(),
                    binding.editExampleVi.getText().toString().trim());
            setResult(RESULT_OK);
            finish();
        } catch (IOException error) {
            Toast.makeText(this, error.getLocalizedMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
