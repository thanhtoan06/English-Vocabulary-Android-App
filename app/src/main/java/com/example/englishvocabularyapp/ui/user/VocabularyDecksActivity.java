package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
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
import com.example.englishvocabularyapp.databinding.ActivityVocabularyDecksBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;

public class VocabularyDecksActivity extends AppCompatActivity {
    private static final String STATE_FOLDER = "folder";

    private ActivityVocabularyDecksBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private String folder = "";
    private final Runnable dataChanged = () -> {
        store.reload();
        render();
    };

    private final ActivityResultLauncher<Intent> deckEditorLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (store != null && result.getResultCode() == RESULT_OK) {
                    store.reload();
                    render();
                }
            });
    private final ActivityResultLauncher<Intent> csvLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (store != null) dataChanged.run();
            });

    static Intent intent(Context context) {
        return new Intent(context, VocabularyDecksActivity.class);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        if (state != null) folder = state.getString(STATE_FOLDER, "");

        binding = ActivityVocabularyDecksBinding.inflate(getLayoutInflater());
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

        binding.listDecks.setEmptyView(binding.emptyMessage);
        binding.btnBack.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        binding.btnCreateDeck.setOnClickListener(view -> editDeck(null));
        binding.btnCreateFolder.setOnClickListener(view -> editFolder(null));
        binding.btnCsv.setOnClickListener(view ->
                csvLauncher.launch(VocabularyCsvActivity.intent(this, null)));
        binding.deckSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                render();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (folder.isEmpty()) {
                    finish();
                } else {
                    folder = "";
                    render();
                }
            }
        });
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
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_FOLDER, folder);
    }

    private void render() {
        if (binding == null || store == null) return;
        if (!folder.isEmpty() && !store.folders.names().contains(folder)) folder = "";
        boolean atRoot = folder.isEmpty();
        binding.tvTitle.setText(atRoot ? getString(R.string.personal_decks) : folder);
        binding.tvDescription.setText(atRoot
                ? getString(R.string.vocabulary_decks_count,
                        store.folders.names().size(), store.decks().size())
                : getString(R.string.total_decks, store.folders.decks(folder).size()));
        binding.btnCreateFolder.setVisibility(atRoot ? View.VISIBLE : View.GONE);
        binding.btnCsv.setVisibility(atRoot ? View.VISIBLE : View.GONE);

        boolean hasItems = atRoot
                ? !store.folders.names().isEmpty() || !store.decks().isEmpty()
                : !store.folders.decks(folder).isEmpty();
        binding.deckSearchBox.setVisibility(hasItems ? View.VISIBLE : View.GONE);
        String query = binding.deckSearch.getText() == null ? "" : binding.deckSearch.getText().toString();
        binding.listDecks.setAdapter(new VocabularyDecksAdapter(this, store, folder, query,
                this::openFolder,
                name -> startActivity(VocabularyDeckActivity.intent(this, name)),
                this::editDeck,
                this::render));
    }

    private void openFolder(String name) {
        folder = name;
        if (binding.deckSearch.getText() != null) {
            binding.deckSearch.setText("");
        }
        render();
    }

    private void editDeck(String name) {
        String targetFolder = name == null ? folder : store.deckFolder(name);
        deckEditorLauncher.launch(VocabularyDeckEditorActivity.intent(
                this, name, targetFolder, false));
    }

    void editFolder(String oldName) {
        EditText field = new EditText(this);
        field.setHint(R.string.folder_name);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setText(oldName == null ? "" : oldName);
        field.setSelectAllOnFocus(true);
        int margin = getResources().getDimensionPixelSize(R.dimen.screen_margin);
        FrameLayout container = new FrameLayout(this);
        container.setPadding(margin, 0, margin, 0);
        container.addView(field, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        new MaterialAlertDialogBuilder(this)
                .setTitle(oldName == null ? R.string.create_folder : R.string.edit_folder)
                .setView(container)
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_save, (dialog, which) -> {
                    try {
                        store.folders.save(oldName, field.getText().toString().trim());
                        dataChanged.run();
                    } catch (IllegalArgumentException error) {
                        Toast.makeText(this, error.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
