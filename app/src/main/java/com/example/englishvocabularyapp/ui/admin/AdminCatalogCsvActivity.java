package com.example.englishvocabularyapp.ui.admin;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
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
import com.example.englishvocabularyapp.catalog.CatalogImport;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.CatalogRepository.Snapshot;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.LearningCatalog.Entry;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ActivityAdminCatalogCsvBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminCatalogCsvActivity extends AppCompatActivity {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<String[]> importPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::readPreview);
    private final ActivityResultLauncher<String> exportPicker = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), this::writeExport);

    private ActivityAdminCatalogCsvBinding binding;
    private CatalogRepository repository;
    private Snapshot snapshot;
    private LearningCatalog pendingCatalog;
    private boolean busy;

    public static Intent intent(Context context) {
        return new Intent(context, AdminCatalogCsvActivity.class);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAdminCatalogCsvBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        WindowCompat.getInsetsController(getWindow(), binding.getRoot())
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

        repository = new CatalogRepository(this);
        binding.tvDescription.setText(getString(R.string.admin_csv_description, CatalogImport.HEADER));
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnImport.setOnClickListener(v -> confirmImport());
        binding.btnExport.setOnClickListener(v -> exportPicker.launch("kho-tu-vung-mau.csv"));
        binding.btnConfirm.setOnClickListener(v -> saveImported());
        loadCatalog();
    }

    private void loadCatalog() {
        setBusy(true);
        repository.load(true).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            setBusy(false);
            if (!task.isSuccessful() || task.getResult() == null) {
                Toast.makeText(this, R.string.admin_word_load_error, Toast.LENGTH_LONG).show();
                return;
            }
            snapshot = task.getResult();
            binding.btnExport.setEnabled(!snapshot.catalog.words.isEmpty());
        });
    }

    private void confirmImport() {
        if (busy || snapshot == null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.vocabulary_csv_import)
                .setMessage(getString(R.string.admin_csv_format_help, CatalogImport.HEADER))
                .setPositiveButton(R.string.vocabulary_csv_import, (dialog, which) ->
                        importPicker.launch(new String[]{
                                "text/*", "application/json", "application/vnd.ms-excel",
                                "application/csv", "application/octet-stream"
                        }))
                .setNegativeButton(R.string.catalog_cancel, null)
                .show();
    }

    private void readPreview(Uri uri) {
        if (uri == null || snapshot == null) {
            return;
        }
        setBusy(true);
        repository.preview(uri, snapshot).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            setBusy(false);
            if (!task.isSuccessful() || task.getResult() == null) {
                Exception failure = task.getException();
                String message = failure != null && failure.getMessage() != null
                        ? failure.getMessage() : getString(R.string.vocabulary_csv_open_failed);
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.vocabulary_csv_import)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
                return;
            }
            pendingCatalog = task.getResult();
            showPreview(pendingCatalog);
        });
    }

    private void showPreview(LearningCatalog next) {
        int words = next.words.size() - snapshot.catalog.words.size();
        int topics = next.topics.size() - snapshot.catalog.topics.size();
        Map<String, Integer> addedByTopic = new LinkedHashMap<>();
        List<String> rows = new ArrayList<>();
        next.words.forEach((id, item) -> {
            if (!snapshot.catalog.words.containsKey(id)) {
                addedByTopic.merge(item.topicId, 1, Integer::sum);
                rows.add(item.word + " — " + WordContent.summary(item.meaning));
            }
        });
        StringBuilder summary = new StringBuilder();
        summary.append("Sẽ thêm ").append(words).append(" từ vào ").append(addedByTopic.size())
                .append(" chủ đề (").append(topics).append(" chủ đề mới).");
        binding.tvDescription.setText(summary.toString());
        binding.listPreview.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
        binding.btnConfirm.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
        binding.listPreview.setAdapter(new ArrayAdapter<>(this, R.layout.item_selectable_text, rows));
    }

    private void saveImported() {
        if (busy || snapshot == null || pendingCatalog == null) {
            return;
        }
        setBusy(true);
        repository.save(snapshot, pendingCatalog).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            setBusy(false);
            if (!task.isSuccessful()) {
                Exception failure = task.getException();
                String message = failure != null && failure.getMessage() != null
                        ? failure.getMessage() : getString(R.string.admin_word_save_error);
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, R.string.admin_topic_save_done, Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        });
    }

    private void writeExport(Uri uri) {
        if (uri == null || snapshot == null) {
            return;
        }
        LearningCatalog catalog = snapshot.catalog;
        setBusy(true);
        WORKER.execute(() -> {
            try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
                if (stream == null) {
                    throw new IOException(getString(R.string.vocabulary_csv_write_failed));
                }
                OutputStreamWriter writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
                writer.write('\uFEFF');
                writer.write(CatalogImport.HEADER);
                writer.write('\n');
                for (Entry entry : catalog.words.values()) {
                    String topic = catalog.topics.getOrDefault(entry.topicId, "");
                    writer.write(csvCell(topic));
                    writer.write(',');
                    writer.write(csvCell(entry.word));
                    writer.write(',');
                    writer.write(csvCell(joinPipe(entry.meaning)));
                    writer.write(',');
                    writer.write(csvCell(entry.ipa));
                    writer.write(',');
                    writer.write(csvCell(entry.partOfSpeech));
                    writer.write(',');
                    writer.write(csvCell(joinPipe(entry.exampleEn)));
                    writer.write(',');
                    writer.write(csvCell(joinPipe(entry.exampleVi)));
                    writer.write('\n');
                }
                writer.flush();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setBusy(false);
                    Toast.makeText(this, R.string.vocabulary_csv_export_success, Toast.LENGTH_SHORT).show();
                });
            } catch (IOException | SecurityException error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setBusy(false);
                    Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void setBusy(boolean loading) {
        busy = loading;
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnImport.setEnabled(!loading);
        binding.btnExport.setEnabled(!loading && snapshot != null && !snapshot.catalog.words.isEmpty());
        binding.btnConfirm.setEnabled(!loading);
    }

    private static String joinPipe(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        return String.join("||", WordContent.items(raw));
    }

    private static String csvCell(String value) {
        String text = value == null ? "" : value;
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
