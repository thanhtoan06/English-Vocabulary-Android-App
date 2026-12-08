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
import com.example.englishvocabularyapp.databinding.ActivityStudyBinding;

public class StudyActivity extends AppCompatActivity {

    private ActivityStudyBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityStudyBinding.inflate(getLayoutInflater());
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
        binding.bottomNav.setSelectedItemId(R.id.nav_study);
        binding.bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                startActivityNoAnimation(UserHomeActivity.class);
                finish();
                return true;
            } else if (itemId == R.id.nav_study) {
                return true;
            } else if (itemId == R.id.nav_practice) {
                startActivityNoAnimation(PracticeActivity.class);
                finish();
                return true;
            } else if (itemId == R.id.nav_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return false;
            }
            return false;
        });
    }

    private void setupClicks() {
        binding.cardTopics.setOnClickListener(v ->
                Toast.makeText(this, "Kho bộ từ mẫu theo chủ đề (Module của Toản)", Toast.LENGTH_SHORT).show());

        binding.cardDecks.setOnClickListener(v ->
                Toast.makeText(this, "Bộ từ vựng cá nhân & Import/Export CSV (Module của Toản)", Toast.LENGTH_SHORT).show());

        binding.cardFlashcard.setOnClickListener(v ->
                Toast.makeText(this, "Học Flashcard & Ôn tập SRS (Module của Toản)", Toast.LENGTH_SHORT).show());

        binding.cardFavorites.setOnClickListener(v ->
                Toast.makeText(this, "Sổ tay yêu thích sẽ được tích hợp ở Bước 5", Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding.bottomNav.getSelectedItemId() != R.id.nav_study) {
            binding.bottomNav.setSelectedItemId(R.id.nav_study);
        }
    }

    private void startActivityNoAnimation(Class<?> target) {
        Intent intent = new Intent(this, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
    }
}
