package com.example.englishvocabularyapp.ui.user;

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

public class PracticeActivity extends AppCompatActivity {

    private ActivityPracticeBinding binding;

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
                    systemBars.top + 14,
                    v.getPaddingRight(),
                    v.getPaddingBottom()
            );
            return insets;
        });

        setupBottomNavigation();
        setupClicks();
    }

    private void setupBottomNavigation() {
        binding.bottomNav.setSelectedItemId(R.id.nav_practice);
        binding.bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                startActivityNoAnimation(UserHomeActivity.class);
                finish();
                return true;
            } else if (itemId == R.id.nav_study) {
                startActivityNoAnimation(StudyActivity.class);
                finish();
                return true;
            } else if (itemId == R.id.nav_practice) {
                return true;
            } else if (itemId == R.id.nav_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return false;
            }
            return false;
        });
    }

    private void setupClicks() {
        binding.cardPractice.setOnClickListener(v ->
                Toast.makeText(this, "Luyện tập phản xạ 5 dạng bài (Module của Trinh)", Toast.LENGTH_SHORT).show());

        binding.cardLeechWords.setOnClickListener(v ->
                Toast.makeText(this, "Sổ tay từ hay sai (Module của Trinh)", Toast.LENGTH_SHORT).show());

        binding.cardTest.setOnClickListener(v ->
                Toast.makeText(this, "Kiểm tra thử tổng hợp (Module của Sang)", Toast.LENGTH_SHORT).show());

        binding.cardStats.setOnClickListener(v ->
                Toast.makeText(this, "Thống kê cá nhân & Biểu đồ (Module của Sang)", Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding.bottomNav.getSelectedItemId() != R.id.nav_practice) {
            binding.bottomNav.setSelectedItemId(R.id.nav_practice);
        }
    }

    private void startActivityNoAnimation(Class<?> target) {
        Intent intent = new Intent(this, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
    }
}
