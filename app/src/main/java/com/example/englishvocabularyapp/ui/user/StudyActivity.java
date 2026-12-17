package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.os.Bundle;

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
                    systemBars.top + getResources().getDimensionPixelSize(R.dimen.header_padding),
                    v.getPaddingRight(),
                    v.getPaddingBottom()
            );
            return insets;
        });

        TabNavigation.bind(this, R.id.nav_study);
        setupClicks();
    }

    private void setupClicks() {
        binding.cardTopics.setOnClickListener(v ->
                startActivity(new Intent(this, TopicsActivity.class)));

        binding.cardDecks.setOnClickListener(v ->
                startActivity(VocabularyActivity.intent(this, VocabularyActivity.DECKS)));

        binding.cardFlashcard.setOnClickListener(v ->
                startActivity(VocabularyActivity.intent(this, VocabularyActivity.FLASH)));

        binding.cardFavorites.setOnClickListener(v ->
                startActivity(VocabularyActivity.intent(this, VocabularyActivity.FAVORITES)));
    }

}
