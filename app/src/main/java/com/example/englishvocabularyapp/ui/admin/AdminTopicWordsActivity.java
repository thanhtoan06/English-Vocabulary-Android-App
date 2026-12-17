package com.example.englishvocabularyapp.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.CatalogRepository.Snapshot;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.LearningCatalog.Entry;
import com.example.englishvocabularyapp.databinding.ActivityAdminTopicWordsBinding;
import com.example.englishvocabularyapp.databinding.ItemAdminTopicWordBinding;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.FirebaseFirestoreException.Code;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdminTopicWordsActivity extends AppCompatActivity {
    public static final String EXTRA_TOPIC_ID = "admin_topic_id";

    private final ActivityResultLauncher<Intent> wordEditorLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    load();
                }
            });
    private CatalogRepository repository;
    private ActivityAdminTopicWordsBinding binding;
    private Snapshot snapshot;
    private String topicId;
    private boolean loading;
    private String loadError;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAdminTopicWordsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = new CatalogRepository(this);

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            boolean typing = insets.isVisible(WindowInsetsCompat.Type.ime());
            binding.headerBar.setVisibility(typing ? View.GONE : View.VISIBLE);
            root.setPadding(bars.left, typing ? bars.top : 0, bars.right, bars.bottom);
            binding.addWord.setVisibility(typing ? View.GONE : View.VISIBLE);
            return insets;
        });

        topicId = getIntent().getStringExtra(EXTRA_TOPIC_ID);
        binding.backButton.setOnClickListener(view -> finish());
        binding.retry.setOnClickListener(view -> load());
        binding.editTopic.setOnClickListener(view -> editTopic());
        binding.deleteTopic.setOnClickListener(view -> confirmDeleteTopic());
        binding.addWord.setOnClickListener(view -> editWord(null));
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                display();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.search.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) {
                return false;
            }
            binding.search.clearFocus();
            WindowCompat.getInsetsController(getWindow(), binding.getRoot())
                    .hide(WindowInsetsCompat.Type.ime());
            return true;
        });
        binding.wordRows.setEmptyView(binding.empty);

        if (topicId == null || topicId.trim().isEmpty()) {
            showError(getString(R.string.admin_topic_load_error));
        } else {
            load();
        }
    }

    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        loadError = null;
        renderLoading();
        repository.load(true).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            loading = false;
            if (!task.isSuccessful()) {
                boolean denied = task.getException() instanceof FirebaseFirestoreException
                        && ((FirebaseFirestoreException) task.getException()).getCode()
                        == Code.PERMISSION_DENIED;
                loadError = getString(denied ? R.string.admin_users_access_denied
                        : R.string.admin_topic_load_error);
                snapshot = null;
                renderLoading();
                return;
            }
            snapshot = task.getResult();
            if (snapshot == null || !snapshot.catalog.topics.containsKey(topicId)) {
                loadError = getString(R.string.admin_topic_not_found);
                snapshot = null;
                renderLoading();
                return;
            }
            binding.topicTitle.setText(snapshot.catalog.topics.get(topicId));
            renderLoading();
            display();
        });
    }

    private void renderLoading() {
        binding.loadingState.setVisibility(loading || loadError != null ? View.VISIBLE : View.GONE);
        binding.wordRows.setVisibility(loading || loadError != null ? View.GONE : View.VISIBLE);
        binding.empty.setVisibility(View.GONE);
        binding.addWord.setEnabled(!loading && loadError == null);
        if (loading) {
            binding.loadingText.setText(R.string.catalog_loading);
            binding.retry.setVisibility(View.GONE);
        } else if (loadError != null) {
            binding.loadingText.setText(loadError);
            binding.retry.setVisibility(topicId == null || loadError.equals(
                    getString(R.string.admin_topic_not_found)) ? View.GONE : View.VISIBLE);
        }
    }

    private void display() {
        if (snapshot == null || loading || loadError != null) {
            return;
        }
        LearningCatalog catalog = snapshot.catalog;
        String query = LearningCatalog.searchKey(binding.search.getText().toString());
        List<String> matches = new ArrayList<>();
        for (String id : catalog.words.keySet()) {
            Entry entry = catalog.words.get(id);
            if (topicId.equals(entry.topicId) && entry.searchText.contains(query)) {
                matches.add(id);
            }
        }
        matches.sort((first, second) -> catalog.words.get(first).word
                .compareToIgnoreCase(catalog.words.get(second).word));
        int total = 0;
        for (Entry entry : catalog.words.values()) {
            if (topicId.equals(entry.topicId)) {
                total++;
            }
        }
        binding.wordCount.setText(getString(R.string.admin_topic_word_count, matches.size(), total));
        binding.empty.setText(query.isEmpty() ? R.string.catalog_empty_words
                : R.string.catalog_empty_search);
        binding.wordRows.setVisibility(matches.isEmpty() ? View.GONE : View.VISIBLE);
        binding.empty.setVisibility(matches.isEmpty() ? View.VISIBLE : View.GONE);
        binding.wordRows.setAdapter(new ArrayAdapter<String>(
                this, R.layout.item_admin_topic_word, matches) {
        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            ItemAdminTopicWordBinding row = recycled == null
                    ? ItemAdminTopicWordBinding.inflate(getLayoutInflater(), parent, false)
                    : ItemAdminTopicWordBinding.bind(recycled);
            String id = matches.get(position);
            Entry entry = catalog.words.get(id);
                row.title.setText(entry.word + "  ·  " + entry.partOfSpeech);
                row.detail.setText("/" + entry.ipa + "/  ·  " + entry.meaning);
                row.edit.setContentDescription(getString(R.string.catalog_edit) + " " + entry.word);
                row.edit.setOnClickListener(view -> editWord(id));
                row.delete.setContentDescription(getString(R.string.catalog_delete) + " " + entry.word);
                row.delete.setOnClickListener(view -> confirmDeleteWord(id));
                return row.getRoot();
            }
        });
        binding.wordRows.setOnItemClickListener((parent, view, position, itemId) ->
                editWord(matches.get(position)));
    }

    private void editWord(String id) {
        if (snapshot == null || loadError != null) {
            return;
        }
        Intent intent = new Intent(this, AdminWordEditorActivity.class);
        intent.putExtra(AdminWordEditorActivity.EXTRA_TOPIC_ID, topicId);
        if (id != null) {
            intent.putExtra(AdminWordEditorActivity.EXTRA_WORD_ID, id);
        }
        wordEditorLauncher.launch(intent);
    }

    private void editTopic() {
        if (snapshot == null || loadError != null) {
            return;
        }
        new CatalogEditor(this, snapshot.catalog, topicId, this::save).show();
    }

    private void confirmDeleteWord(String id) {
        if (snapshot == null || loading) {
            return;
        }
        Entry entry = snapshot.catalog.words.get(id);
        if (entry == null) {
            return;
        }
        LearningCatalog next = snapshot.catalog.copy();
        next.deleteWord(id);
        AlertDialog confirm = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.catalog_delete)
                .setMessage(getString(R.string.admin_word_delete_confirm, entry.word))
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete, null)
                .show();
        confirm.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> save(next, confirm, null));
    }

    private void confirmDeleteTopic() {
        if (snapshot == null || loading) {
            return;
        }
        String name = snapshot.catalog.topics.get(topicId);
        if (name == null) {
            return;
        }
        int wordCount = 0;
        for (Entry entry : snapshot.catalog.words.values()) {
            if (topicId.equals(entry.topicId)) {
                wordCount++;
            }
        }
        LearningCatalog next = snapshot.catalog.copy();
        next.deleteTopic(topicId);
        AlertDialog confirm = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_topic_delete)
                .setMessage(getString(R.string.admin_topic_delete_confirm, name, wordCount))
                .setNegativeButton(R.string.catalog_cancel, null)
                .setPositiveButton(R.string.catalog_delete, null)
                .show();
        confirm.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> save(next, confirm, null));
    }

    private void save(LearningCatalog next, AlertDialog dialog, String selectedTopic) {
        if (loading || snapshot == null) {
            return;
        }
        loading = true;
        renderLoading();
        repository.save(snapshot, next).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            loading = false;
            if (!task.isSuccessful()) {
                renderLoading();
                Exception failure = task.getException();
                String message = failure == null || failure.getMessage() == null
                        ? getString(R.string.admin_topic_save_error) : failure.getMessage();
                if (!dialog.isShowing()) {
                    dialog.show();
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                            .setOnClickListener(view -> save(next, dialog, selectedTopic));
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                return;
            }
            snapshot = task.getResult();
            setResult(RESULT_OK);
            if (dialog.isShowing()) {
                dialog.dismiss();
            }
            if (!snapshot.catalog.topics.containsKey(topicId)) {
                finish();
                return;
            }
            binding.topicTitle.setText(snapshot.catalog.topics.get(topicId));
            renderLoading();
            display();
            Toast.makeText(this, R.string.admin_topic_save_done, Toast.LENGTH_SHORT).show();
        });
    }

    private void showError(String message) {
        loadError = message;
        loading = false;
        renderLoading();
    }
}
