package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyDeckEditorBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import android.widget.ArrayAdapter;

public class VocabularyDeckEditorActivity extends AppCompatActivity {
    static final String EXTRA_OLD_NAME = "old_deck_name";
    static final String EXTRA_FOLDER = "deck_folder";
    static final String EXTRA_SAVED_NAME = "saved_deck_name";
    static final String EXTRA_FROM_DECK = "editing_current_deck";

    private ActivityVocabularyDeckEditorBinding binding;
    private VocabularyStore store;
    private String oldName;
    private boolean fromDeck;

    static Intent intent(Context context, String oldName, String folder, boolean fromDeck) {
        Intent intent = new Intent(context, VocabularyDeckEditorActivity.class)
                .putExtra(EXTRA_FOLDER, folder)
                .putExtra(EXTRA_FROM_DECK, fromDeck);
        if (oldName != null) intent.putExtra(EXTRA_OLD_NAME, oldName);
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
        oldName = getIntent().getStringExtra(EXTRA_OLD_NAME);
        fromDeck = getIntent().getBooleanExtra(EXTRA_FROM_DECK, false);
        binding = ActivityVocabularyDeckEditorBinding.inflate(getLayoutInflater());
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

        binding.tvTitle.setText(oldName == null ? R.string.vocabulary_deck_create_title
                : R.string.vocabulary_deck_edit_title);
        binding.tvDescription.setText(R.string.vocabulary_deck_editor_description);
        binding.editDeck.setText(oldName == null ? "" : oldName);
        binding.editDescription.setText(oldName == null ? "" : store.deckDescription(oldName));
        binding.editFolder.setText(oldName == null
                ? getIntent().getStringExtra(EXTRA_FOLDER) : store.deckFolder(oldName));
        binding.editFolder.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, store.folders.names()));
        binding.editFolder.setOnClickListener(view -> binding.editFolder.showDropDown());
        binding.btnBack.setOnClickListener(view -> finish());
        binding.btnSave.setOnClickListener(view -> saveDeck());
    }

    private void saveDeck() {
        String name = binding.editDeck.getText().toString().trim();
        String description = binding.editDescription.getText().toString().trim();
        String folder = binding.editFolder.getText().toString().trim();
        if (!store.saveDeck(oldName, name, description, folder)) {
            binding.editDeck.setError(getString(R.string.vocabulary_deck_name_unavailable));
            return;
        }
        setResult(RESULT_OK, new Intent()
                .putExtra(EXTRA_SAVED_NAME, name)
                .putExtra(EXTRA_FROM_DECK, fromDeck));
        finish();
    }
}
