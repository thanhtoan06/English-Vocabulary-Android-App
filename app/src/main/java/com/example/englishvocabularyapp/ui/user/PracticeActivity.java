package com.example.englishvocabularyapp.ui.user;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.databinding.ActivityPracticeBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Collections;
import java.util.List;

public class PracticeActivity extends AppCompatActivity {

    private static final String EXTRA_VOCABULARY_SELECTED = "vocabulary_selected";
    private static final String EXTRA_CHOOSE_MODE = "choose_mode";
    private ActivityPracticeBinding binding;
    private VocabularyStore store;
    private List<VocabularyStore.Word> selectedVocabulary = Collections.emptyList();
    private final Runnable dataChanged = this::updateLeechBadge;

    static Intent forSelectedVocabulary(Context context) {
        return new Intent(context, PracticeActivity.class).putExtra(EXTRA_VOCABULARY_SELECTED, true);
    }

    /** Dùng cho "Ôn tập khắc phục" (từ hay sai): mở sẵn hộp chọn dạng bài. */
    static Intent forReview(Context context) {
        return forSelectedVocabulary(context).putExtra(EXTRA_CHOOSE_MODE, true);
    }

    // Module luyện tập đọc danh sách theo đúng thứ tự đã chọn ở màn nguồn.
    List<VocabularyStore.Word> getSelectedVocabulary() {
        return selectedVocabulary;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityPracticeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.headerBar, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    v.getPaddingLeft(),
                    systemBars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    v.getPaddingRight(),
                    v.getPaddingBottom()
            );
            return insets;
        });

        if (FirebaseManager.getInstance().getCurrentUid() != null) {
            store = new VocabularyStore(this);
        }
        loadSelection(getIntent());
        TabNavigation.bind(this, R.id.nav_practice);
        setupClicks();
        if (getIntent().getBooleanExtra(EXTRA_CHOOSE_MODE, false) && !selectedVocabulary.isEmpty()) {
            showModeDialog();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store != null) {
            store.data.observe(dataChanged);
            updateLeechBadge();
        }
    }

    @Override
    protected void onPause() {
        if (store != null) store.data.remove(dataChanged);
        super.onPause();
    }

    private void loadSelection(Intent intent) {
        if (store != null && intent.getBooleanExtra(EXTRA_VOCABULARY_SELECTED, false)) {
            selectedVocabulary = store.practiceWords();
            if (!selectedVocabulary.isEmpty()) {
                binding.tvPracticeSource.setText(
                        getString(R.string.practice_selected_hint, selectedVocabulary.size()));
            }
        }
    }

    private void updateLeechBadge() {
        if (store == null) return;
        int count = new LeechStore(store).count();
        if (count > 0) {
            binding.tvLeechBadge.setText(getString(R.string.leech_badge, count));
            binding.tvLeechBadge.setBackgroundResource(R.drawable.bg_pill_error);
            binding.tvLeechBadge.setTextColor(ContextCompat.getColor(this, R.color.error));
        } else {
            binding.tvLeechBadge.setText(getString(R.string.leech_badge, 0));
            binding.tvLeechBadge.setBackgroundResource(R.drawable.bg_word_status_new);
            binding.tvLeechBadge.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void showModeDialog() {
        PracticeMode[] modes = PracticeMode.values();
        CharSequence[] titles = new CharSequence[modes.length];
        for (int i = 0; i < modes.length; i++) titles[i] = getString(modes[i].title);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.practice_choose_mode)
                .setItems(titles, (dialog, which) ->
                        startActivity(PracticeSessionActivity.intent(this, modes[which])))
                .setNegativeButton(R.string.catalog_cancel, null)
                .show();
    }

    private void setupClicks() {
        binding.cardPractice.setOnClickListener(v -> {
            if (selectedVocabulary.isEmpty()) {
                startActivity(VocabularySourcesActivity.intent(this, true));
            } else {
                showModeDialog();
            }
        });

        binding.cardLeechWords.setOnClickListener(v ->
                startActivity(new Intent(this, LeechWordsActivity.class)));

        // Hai mục dưới thuộc phần của Sang (Kiểm tra thử, Thống kê) - giữ nguyên.
        binding.cardTest.setOnClickListener(v ->
                Toast.makeText(this, R.string.feature_unavailable, Toast.LENGTH_SHORT).show());

        binding.cardStats.setOnClickListener(v ->
                Toast.makeText(this, R.string.feature_unavailable, Toast.LENGTH_SHORT).show());
    }

}
