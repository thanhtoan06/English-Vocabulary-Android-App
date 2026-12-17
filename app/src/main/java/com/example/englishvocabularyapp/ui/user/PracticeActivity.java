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
import com.example.englishvocabularyapp.databinding.ActivityPracticeBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.util.Collections;
import java.util.List;

public class PracticeActivity extends AppCompatActivity {

    private static final String EXTRA_VOCABULARY_SELECTED = "vocabulary_selected";
    private ActivityPracticeBinding binding;
    private List<VocabularyStore.Word> selectedVocabulary = Collections.emptyList();

    static Intent forSelectedVocabulary(Context context) {
        return new Intent(context, PracticeActivity.class).putExtra(EXTRA_VOCABULARY_SELECTED, true);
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

        if (getIntent().getBooleanExtra(EXTRA_VOCABULARY_SELECTED, false)
                && FirebaseManager.getInstance().getCurrentUid() != null) {
            selectedVocabulary = new VocabularyStore(this).practiceWords();
            if (!selectedVocabulary.isEmpty()) {
                binding.tvPracticeSource.setText("Đã chọn " + selectedVocabulary.size() + " từ");
            }
        }
        TabNavigation.bind(this, R.id.nav_practice);
        setupClicks();
    }

    private void setupClicks() {
        binding.cardPractice.setOnClickListener(v -> {
            if (selectedVocabulary.isEmpty()) {
                startActivity(VocabularyActivity.intent(this, VocabularyActivity.PRACTICE_SOURCE));
            } else {
                Toast.makeText(this, "Đã chọn " + selectedVocabulary.size()
                        + " từ. Bài luyện tập chưa khả dụng.", Toast.LENGTH_SHORT).show();
            }
        });

        binding.cardLeechWords.setOnClickListener(v ->
                Toast.makeText(this, R.string.feature_unavailable, Toast.LENGTH_SHORT).show());

        binding.cardTest.setOnClickListener(v ->
                Toast.makeText(this, R.string.feature_unavailable, Toast.LENGTH_SHORT).show());

        binding.cardStats.setOnClickListener(v ->
                Toast.makeText(this, R.string.feature_unavailable, Toast.LENGTH_SHORT).show());
    }

}
