package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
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
        View content = getLayoutInflater().inflate(R.layout.dialog_practice_source, null);
        ImageView icon = content.findViewById(R.id.practiceSourceIcon);
        TextView title = content.findViewById(R.id.practiceSourceTitle);
        View currentRow = content.findViewById(R.id.practiceSourceCurrent);
        TextView currentTitle = content.findViewById(R.id.practiceSourceCurrentTitle);
        View pickRow = content.findViewById(R.id.practiceSourcePick);
        View randomRow = content.findViewById(R.id.practiceSourceRandom);
        TextView randomTitle = content.findViewById(R.id.practiceSourceRandomTitle);

        icon.setImageResource(modeIcon(mode));
        title.setText(mode.title);
        randomTitle.setText(getString(R.string.practice_random_words, PracticeSessionActivity.SESSION_SIZE));

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();

        if (!current.isEmpty()) {
            currentRow.setVisibility(View.VISIBLE);
            currentTitle.setText(getString(R.string.practice_use_current_words, current.size()));
            currentRow.setOnClickListener(view -> {
                dialog.dismiss();
                startSession(mode, current);
            });
        }
        pickRow.setOnClickListener(view -> {
            dialog.dismiss();
            startActivity(VocabularySourcesActivity.intentForPractice(this, mode));
        });
        randomRow.setOnClickListener(view -> {
            dialog.dismiss();
            startSession(mode, WordSelectionSampler.pick(store.allWords(), word -> word.id,
                    Collections.emptySet(), PracticeSessionActivity.SESSION_SIZE, new Random()));
        });
        content.findViewById(R.id.practiceSourceCancel).setOnClickListener(view -> dialog.dismiss());

        dialog.setOnShowListener(shown -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                int horizontalMargin = Math.round(20 * getResources().getDisplayMetrics().density);
                int width = getResources().getDisplayMetrics().widthPixels - horizontalMargin * 2;
                dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        dialog.show();
    }

    private int modeIcon(PracticeMode mode) {
        if (mode == PracticeMode.VI_EN) return R.drawable.ic_practice_vi_en;
        if (mode == PracticeMode.FILL) return R.drawable.ic_practice_fill;
        if (mode == PracticeMode.MATCH) return R.drawable.ic_practice_match;
        if (mode == PracticeMode.LISTEN) return R.drawable.ic_practice_listen;
        return R.drawable.ic_practice_en_vi;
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
