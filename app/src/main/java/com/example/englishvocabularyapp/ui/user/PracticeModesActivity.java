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
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityPracticeModesBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class PracticeModesActivity extends AppCompatActivity {
    private static final String EXTRA_VOCABULARY_SELECTED = "vocabulary_selected";

    private ActivityPracticeModesBinding binding;
    private VocabularyStore store;
    private boolean vocabularySelected;

    static Intent intent(Context context) {
        return new Intent(context, PracticeModesActivity.class);
    }

    static Intent forSelectedVocabulary(Context context) {
        return new Intent(context, PracticeModesActivity.class)
                .putExtra(EXTRA_VOCABULARY_SELECTED, true);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            finish();
            return;
        }
        store = new VocabularyStore(this);
        vocabularySelected = getIntent().getBooleanExtra(EXTRA_VOCABULARY_SELECTED, false);

        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        binding = ActivityPracticeModesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            binding.headerBar.setPadding(
                    binding.headerBar.getPaddingLeft(),
                    bars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    binding.headerBar.getPaddingRight(),
                    binding.headerBar.getPaddingBottom()
            );
            return insets;
        });

        binding.btnBack.setOnClickListener(v -> finish());

        if (vocabularySelected) {
            List<VocabularyStore.Word> selected = store.practiceWords();
            if (!selected.isEmpty()) {
                binding.tvSubtitle.setText(getString(R.string.practice_modes_selected_subtitle, selected.size()));
            } else {
                vocabularySelected = false;
            }
        }

        binding.cardModeEnVi.setOnClickListener(v -> openMode(PracticeMode.EN_VI));
        binding.cardModeViEn.setOnClickListener(v -> openMode(PracticeMode.VI_EN));
        binding.cardModeFill.setOnClickListener(v -> openMode(PracticeMode.FILL));
        binding.cardModeMatch.setOnClickListener(v -> openMode(PracticeMode.MATCH));
        binding.cardModeListen.setOnClickListener(v -> openMode(PracticeMode.LISTEN));
    }

    private void openMode(PracticeMode mode) {
        store.reload();
        List<VocabularyStore.Word> current = vocabularySelected ? store.practiceWords() : Collections.emptyList();
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (!current.isEmpty()) {
            labels.add(getString(R.string.practice_use_current_words, current.size()));
            actions.add(() -> startSession(mode, current));
        }
        labels.add(getString(R.string.practice_pick_words));
        actions.add(() -> startActivity(VocabularySourcesActivity.intentForPractice(this, mode)));
        labels.add(getString(R.string.practice_random_words, PracticeSessionActivity.SESSION_SIZE));
        actions.add(() -> startSession(mode, WordSelectionSampler.pick(store.allWords(), word -> word.id,
                Collections.emptySet(), PracticeSessionActivity.SESSION_SIZE, new Random())));
        new MaterialAlertDialogBuilder(this).setTitle(mode.title)
                .setItems(labels.toArray(new String[0]), (dialog, index) -> actions.get(index).run())
                .setNegativeButton(R.string.catalog_cancel, null).show();
    }

    private void startSession(PracticeMode mode, List<VocabularyStore.Word> words) {
        if (words.isEmpty() || (mode == PracticeMode.MATCH && words.size() < 2)) {
            Toast.makeText(this, words.isEmpty() ? R.string.practice_need_words
                    : R.string.practice_need_two_words, Toast.LENGTH_SHORT).show();
            return;
        }
        store.setPracticeWords(words);
        startActivity(PracticeSessionActivity.intent(this, mode));
    }
}
