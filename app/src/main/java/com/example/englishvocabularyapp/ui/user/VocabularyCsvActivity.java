package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ActivityVocabularyCsvBinding;
import com.example.englishvocabularyapp.ui.user.VocabularyStore.Word;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VocabularyCsvActivity extends AppCompatActivity {
    private static final String EXTRA_DECK = "csv_deck";
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<String[]> importPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::readPreview);
    private final ActivityResultLauncher<String> exportPicker = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), this::writeFile);
    private ActivityVocabularyCsvBinding binding;
    private VocabularyStore store;
    private String deck;
    private List<Word> preview;

    static Intent intent(Context context, String deck) {
        return new Intent(context, VocabularyCsvActivity.class).putExtra(EXTRA_DECK, deck);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        deck = getIntent().getStringExtra(EXTRA_DECK);
        binding = ActivityVocabularyCsvBinding.inflate(getLayoutInflater());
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
        binding.tvTitle.setText(R.string.vocabulary_csv_title);
        binding.tvDescription.setText(deck == null
                ? getString(R.string.vocabulary_csv_library_description)
                : getString(R.string.vocabulary_csv_deck_description, deck));
        if (deck != null && store.savedWords(VocabularyStore.deckKey(deck)).isEmpty()) {
            binding.btnExport.setVisibility(View.GONE);
        }
        binding.btnBack.setOnClickListener(view -> finish());
        binding.btnImport.setOnClickListener(view -> confirmImport());
        binding.btnExport.setOnClickListener(view -> exportPicker.launch(
                getString(R.string.vocabulary_csv_file_name)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store != null && !store.data.uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
        }
    }

    private void confirmImport() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.vocabulary_csv_import)
                .setMessage(R.string.vocabulary_csv_format_help)
                .setPositiveButton(R.string.vocabulary_csv_import,
                        (dialog, which) -> importPicker.launch(new String[]{"*/*"}))
                .setNegativeButton(R.string.catalog_cancel, null)
                .show();
    }

    private void readPreview(Uri uri) {
        if (uri == null) return;
        binding.btnImport.setEnabled(false);
        WORKER.execute(() -> {
            try (InputStream stream = getContentResolver().openInputStream(uri)) {
                if (stream == null) throw new IOException(getString(R.string.vocabulary_csv_open_failed));
                List<Word> rows = VocabularyCsv.read(
                        this,
                        new InputStreamReader(stream, StandardCharsets.UTF_8.newDecoder()));
                onActive(() -> showPreview(rows));
            } catch (IOException | SecurityException error) {
                onActive(() -> {
                    binding.btnImport.setEnabled(true);
                    showError(error);
                });
            }
        });
    }

    private void showPreview(List<Word> rows) {
        preview = rows;
        binding.actions.setVisibility(View.GONE);
        binding.listPreview.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvDescription.setText(rows.isEmpty()
                ? getString(R.string.vocabulary_csv_empty_preview)
                : getString(R.string.vocabulary_csv_preview_summary, rows.size(),
                        deck == null ? getString(R.string.vocabulary_csv_library_name) : deck));
        if (rows.isEmpty()) return;

        List<String> labels = new ArrayList<>();
        for (Word word : rows) {
            labels.add(WordContent.wordLabel(word.english, word.partOfSpeech)
                    + "\n" + word.summary());
        }
        binding.listPreview.setAdapter(new ArrayAdapter<>(this, R.layout.item_selectable_text, labels));
        binding.btnConfirm.setVisibility(View.VISIBLE);
        binding.btnConfirm.setOnClickListener(view -> importPreview());
    }

    private void importPreview() {
        if (preview == null || preview.isEmpty()) return;
        binding.btnConfirm.setEnabled(false);
        List<Word> rows = preview;
        WORKER.execute(() -> {
            try {
                int count = store.importWords(rows, deck);
                onActive(() -> {
                    Toast.makeText(this, count == 0
                            ? getString(R.string.vocabulary_csv_import_none)
                            : getString(R.string.vocabulary_csv_import_count, count),
                            Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                });
            } catch (IOException error) {
                onActive(() -> {
                    binding.btnConfirm.setEnabled(true);
                    showError(error);
                });
            }
        });
    }

    private void writeFile(Uri uri) {
        if (uri == null) return;
        binding.btnExport.setEnabled(false);
        WORKER.execute(() -> {
            try (OutputStream stream = getContentResolver().openOutputStream(uri, "wt")) {
                if (stream == null) throw new IOException(getString(R.string.vocabulary_csv_write_failed));
                try (OutputStreamWriter writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8)) {
                    store.exportCsv(writer, deck);
                }
                onActive(() -> {
                    Toast.makeText(this, R.string.vocabulary_csv_export_success,
                            Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                });
            } catch (IOException | SecurityException error) {
                onActive(() -> {
                    binding.btnExport.setEnabled(true);
                    showError(error);
                });
            }
        });
    }

    private void showError(Exception error) {
        Log.w("VocabularyCsvActivity", "CSV operation failed", error);
        String message = error.getLocalizedMessage();
        if (message == null || message.trim().isEmpty()) message = error.toString();
        Toast.makeText(this, getString(R.string.vocabulary_csv_error, message),
                Toast.LENGTH_LONG).show();
    }

    private void onActive(Runnable action) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) action.run();
        });
    }
}
