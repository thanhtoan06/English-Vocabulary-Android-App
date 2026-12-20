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

import java.util.List;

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
        if (vocabularySelected) {
            List<VocabularyStore.Word> words = store.practiceWords();
            if (words.isEmpty()) {
                Toast.makeText(this, R.string.practice_need_words, Toast.LENGTH_SHORT).show();
                startActivity(VocabularySourcesActivity.intentForPractice(this, mode));
                return;
            }
            if (mode == PracticeMode.MATCH && words.size() < 2) {
                Toast.makeText(this, R.string.practice_need_two_words, Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(PracticeSessionActivity.intent(this, mode));
        } else {
            startActivity(VocabularySourcesActivity.intentForPractice(this, mode));
        }
    }
}
