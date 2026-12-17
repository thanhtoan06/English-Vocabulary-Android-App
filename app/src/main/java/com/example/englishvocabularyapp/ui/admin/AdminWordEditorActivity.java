package com.example.englishvocabularyapp.ui.admin;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Filter;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.CatalogRepository.Snapshot;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.LearningCatalog.Entry;
import com.example.englishvocabularyapp.databinding.ActivityAdminWordEditorBinding;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.ArrayList;
import java.util.List;

public class AdminWordEditorActivity extends AppCompatActivity {
    public static final String EXTRA_WORD_ID = "admin_word_id";
    public static final String EXTRA_TOPIC_ID = "admin_word_topic_id";

    private ActivityAdminWordEditorBinding binding;
    private CatalogRepository repository;
    private Snapshot snapshot;
    private final List<String> topicIds = new ArrayList<>();
    private final List<String> topicNames = new ArrayList<>();
    private String wordId;
    private String initialTopicId;
    private boolean creatingTopic;
    private boolean loading;
    private boolean saving;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAdminWordEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        WindowCompat.getInsetsController(getWindow(), binding.getRoot()).setAppearanceLightStatusBars(false);
        repository = new CatalogRepository(this);

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            root.setPadding(bars.left, 0, bars.right, Math.max(bars.bottom, ime.bottom));
            binding.headerBar.setPadding(binding.headerBar.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.headerBar.getPaddingRight(), binding.headerBar.getPaddingBottom());
            return insets;
        });

        wordId = getIntent().getStringExtra(EXTRA_WORD_ID);
        initialTopicId = getIntent().getStringExtra(EXTRA_TOPIC_ID);
        if (wordId != null) {
            binding.screenTitle.setText(R.string.catalog_edit_word);
        } else {
            binding.screenTitle.setText(R.string.catalog_add_word);
        }
        binding.backButton.setOnClickListener(view -> finish());
        binding.cancel.setOnClickListener(view -> finish());
        binding.save.setOnClickListener(view -> save());
        binding.retry.setOnClickListener(view -> load());
        load();
    }

    private void load() {
        if (loading || saving) {
            return;
        }
        loading = true;
        renderState();
        repository.load(true).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            loading = false;
            if (!task.isSuccessful()) {
                showError(task.getException() instanceof FirebaseFirestoreException
                        ? R.string.admin_users_access_denied : R.string.admin_word_load_error);
                return;
            }
            snapshot = task.getResult();
            if (snapshot == null) {
                showError(R.string.admin_word_load_error);
                return;
            }
            Entry original = wordId == null ? null : snapshot.catalog.words.get(wordId);
            if (wordId != null && original == null) {
                showError(R.string.admin_word_not_found);
                return;
            }
            topicIds.clear();
            topicNames.clear();
            for (String id : snapshot.catalog.topics.keySet()) {
                topicIds.add(id);
                topicNames.add(snapshot.catalog.topics.get(id));
            }
            bindTopicOptions();
            String selectedTopic = original == null ? initialTopicId : original.topicId;
            int topicPosition = topicIds.indexOf(selectedTopic);
            if (topicPosition < 0 && !topicNames.isEmpty()) {
                topicPosition = 0;
            }
            creatingTopic = false;
            binding.topicBox.setHint(R.string.catalog_select_topic);
            binding.topicSelector.setText(topicPosition < 0 ? "" : topicNames.get(topicPosition), false);
            binding.topicSelector.setThreshold(0);
            binding.topicSelector.setOnItemClickListener((parent, view, position, id) -> {
                String selected = parent.getItemAtPosition(position).toString();
                if (getString(R.string.catalog_add_topic_option).equals(selected)) {
                    creatingTopic = true;
                    binding.topicSelector.setText("", false);
                    binding.topicSelector.dismissDropDown();
                    binding.topicBox.setHint(R.string.catalog_new_topic_name);
                    binding.topicBox.setError(null);
                    binding.topicSelector.requestFocus();
                    return;
                }
                creatingTopic = false;
                binding.topicBox.setHint(R.string.catalog_select_topic);
                binding.topicBox.setError(null);
            });
            if (original != null) {
                binding.word.setText(original.word);
                binding.ipa.setText(original.ipa);
                binding.part.setText(original.partOfSpeech);
                binding.meaning.setText(WordContent.edit(original.meaning));
                binding.exampleEn.setText(WordContent.edit(original.exampleEn));
                binding.exampleVi.setText(WordContent.edit(original.exampleVi));
                binding.screenTitle.setText(R.string.catalog_edit_word);
            } else {
                binding.screenTitle.setText(R.string.catalog_add_word);
            }
            renderState();
        });
    }

    private void save() {
        if (snapshot == null || loading || saving) {
            return;
        }
        LearningCatalog next = snapshot.catalog.copy();
        String topicName = value(binding.topicSelector.getText());
        String topicId;
        try {
            if (creatingTopic) {
                if (topicName.isEmpty()) {
                    binding.topicBox.setError(getString(R.string.catalog_new_topic_name));
                    return;
                }
                topicId = next.putTopic(null, topicName);
            } else {
                int topicPosition = topicNames.indexOf(topicName);
                if (topicPosition < 0) {
                    binding.topicBox.setError(getString(R.string.admin_word_choose_topic));
                    return;
                }
                topicId = topicIds.get(topicPosition);
            }
            binding.topicBox.setError(null);
            next.putWord(wordId, new Entry(topicId,
                    value(binding.word.getText()), value(binding.meaning.getText()),
                    value(binding.ipa.getText()), value(binding.part.getText()),
                    value(binding.exampleEn.getText()), value(binding.exampleVi.getText())));
        } catch (IllegalArgumentException error) {
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        saving = true;
        renderState();
        repository.save(snapshot, next).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            saving = false;
            if (!task.isSuccessful()) {
                renderState();
                Exception failure = task.getException();
                String message = failure == null || TextUtils.isEmpty(failure.getMessage())
                        ? getString(R.string.admin_word_save_error) : failure.getMessage();
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                return;
            }
            setResult(RESULT_OK);
            Toast.makeText(this, R.string.admin_topic_save_done, Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void bindTopicOptions() {
        List<String> options = new ArrayList<>(topicNames);
        options.add(getString(R.string.catalog_add_topic_option));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, options) {
            private final Filter allOptionsFilter = new Filter() {
                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();
                    results.values = options;
                    results.count = options.size();
                    return results;
                }

                @Override
                protected void publishResults(CharSequence constraint, FilterResults results) {
                }
            };

            @Override
            public Filter getFilter() {
                return allOptionsFilter;
            }
        };
        binding.topicSelector.setAdapter(adapter);
    }

    private static String value(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    private void showError(int message) {
        binding.formContent.setVisibility(View.GONE);
        binding.formActions.setVisibility(View.GONE);
        binding.loadingState.setVisibility(View.VISIBLE);
        binding.progress.setVisibility(View.GONE);
        binding.statusText.setText(message);
        binding.retry.setVisibility(message == R.string.admin_word_not_found
                || message == R.string.admin_word_topics_required ? View.GONE : View.VISIBLE);
    }

    private void renderState() {
        boolean wait = loading || saving;
        binding.loadingState.setVisibility(wait ? View.VISIBLE : View.GONE);
        binding.progress.setVisibility(wait ? View.VISIBLE : View.GONE);
        binding.formContent.setVisibility(snapshot != null && !wait ? View.VISIBLE : View.GONE);
        binding.formActions.setVisibility(snapshot != null && !wait ? View.VISIBLE : View.GONE);
        binding.retry.setVisibility(View.GONE);
        if (wait) {
            binding.statusText.setText(saving
                    ? R.string.admin_word_saving : R.string.catalog_loading);
        }
    }
}
