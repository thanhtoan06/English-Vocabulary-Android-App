package com.example.englishvocabularyapp.ui.user;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.databinding.ActivityStudyBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StudyActivity extends AppCompatActivity {

    private ActivityStudyBinding binding;
    private VocabularyStore store;
    private ListenerRegistration catalogWatch;
    private final Runnable refreshCounts = this::renderCounts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding = ActivityStudyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        UserHeaderAvatar.bind(this);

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

    @Override
    protected void onResume() {
        super.onResume();
        renderCounts();
        if (store != null) store.data.observe(refreshCounts);
        catalogWatch = CatalogRepository.watch(this, refreshCounts);
        StreakManager.syncAndCheckCelebration(this);
    }

    @Override
    protected void onPause() {
        if (catalogWatch != null) {
            catalogWatch.remove();
            catalogWatch = null;
        }
        if (store != null) store.data.remove(refreshCounts);
        super.onPause();
    }

    private void setupClicks() {
        binding.cardTopics.setOnClickListener(v ->
                startActivity(new Intent(this, TopicsActivity.class)));

        binding.cardFlashcard.setOnClickListener(v ->
                startActivity(VocabularySourcesActivity.intent(this, false)));

        binding.cardFavorites.setOnClickListener(v ->
                startActivity(new Intent(this, FavoritesActivity.class)));

        setupShortcut(binding.studyResume, R.id.studyResumeTitle, R.id.studyResumeSubtitle,
                R.id.studyResumeIcon, R.string.study_resume_title, R.string.study_resume_new,
                R.drawable.ic_flashcard, R.drawable.bg_tint, R.color.primary);
        setupShortcut(binding.studyDue, R.id.studyDueTitle, R.id.studyDueSubtitle,
                R.id.studyDueIcon, R.string.study_due_title, R.string.study_due_empty,
                R.drawable.ic_calendar, R.drawable.bg_mint, R.color.secondary);
        setupShortcut(binding.studyDifficult, R.id.studyDifficultTitle, R.id.studyDifficultSubtitle,
                R.id.studyDifficultIcon, R.string.study_difficult_title, R.string.study_difficult_empty,
                R.drawable.ic_fire, R.drawable.bg_peach, R.color.warning);
        setupShortcut(binding.studySearch, R.id.studySearchTitle, R.id.studySearchSubtitle,
                R.id.studySearchIcon, R.string.study_search_title, R.string.study_search_subtitle,
                R.drawable.ic_catalog_search, R.drawable.bg_tint, R.color.primary);

        binding.studyResume.setOnClickListener(v -> {
            Intent destination = store != null && !store.lastWords().isEmpty()
                    ? new Intent(this, FlashcardActivity.class)
                    : VocabularySourcesActivity.intent(this, false);
            startActivity(destination);
        });
        binding.studyDue.setOnClickListener(v ->
                startActivity(VocabularyReviewActivity.intent(this, VocabularyReviewActivity.MODE_DUE)));
        binding.studyDifficult.setOnClickListener(v -> {
            if (store == null) return;
            FlashcardSessionLauncher.launch(this, store, store.difficultWords(store.allWords()),
                    VocabularyStore.SOURCE_MIXED, getString(R.string.study_difficult_title));
        });
        binding.studySearch.setOnClickListener(v -> startActivity(TopicsActivity.searchIntent(this)));
    }

    private void setupShortcut(View shortcut, int titleViewId, int subtitleViewId, int iconViewId,
                               int title, int description, int icon, int iconBackground, int iconColor) {
        TextView titleView = shortcut.findViewById(titleViewId);
        TextView subtitleView = shortcut.findViewById(subtitleViewId);
        ImageView iconView = shortcut.findViewById(iconViewId);
        titleView.setText(title);
        subtitleView.setText(description);
        iconView.setImageResource(icon);
        iconView.setBackgroundResource(iconBackground);
        iconView.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, iconColor)));
    }

    private void renderShortcuts(List<VocabularyStore.Word> catalogWords) {
        List<VocabularyStore.Word> session = store.lastWords();
        TextView resumeSubtitle = binding.studyResume.findViewById(R.id.studyResumeSubtitle);
        if (session.isEmpty()) {
            resumeSubtitle.setText(R.string.study_resume_new);
        } else {
            int position = Math.min(store.lastIndex(), session.size() - 1);
            resumeSubtitle.setText(getString(
                    R.string.study_resume_position, position + 1, session.size(), session.get(position).english));
        }

        int due = store.dueWords().size();
        TextView dueSubtitle = binding.studyDue.findViewById(R.id.studyDueSubtitle);
        dueSubtitle.setText(due == 0
                ? getString(R.string.study_due_empty) : getString(R.string.study_due_ready, due));

        int difficult = store.difficultWords(catalogWords).size();
        TextView difficultSubtitle = binding.studyDifficult.findViewById(R.id.studyDifficultSubtitle);
        difficultSubtitle.setText(difficult == 0
                ? getString(R.string.study_difficult_empty) : getString(R.string.study_difficult_ready, difficult));
        binding.studyDifficult.setEnabled(difficult > 0);
    }

    private void renderCounts() {
        if (FirebaseManager.getInstance().getCurrentUid() == null) {
            return;
        }
        if (store == null) {
            store = new VocabularyStore(this);
        } else {
            store.reload();
        }
        List<VocabularyStore.Word> catalogWords = store.allWords();
        renderShortcuts(catalogWords);
        Set<String> topics = new HashSet<>();
        for (VocabularyStore.Word word : catalogWords) {
            if (!word.topic.isEmpty()) topics.add(word.topic);
        }
        if (!catalogWords.isEmpty()) {
            binding.tvTopicsCount.setVisibility(View.VISIBLE);
            binding.tvTopicsCount.setText(getString(R.string.study_topics_count, topics.size(), catalogWords.size()));
        } else {
            binding.tvTopicsCount.setVisibility(View.GONE);
        }

        int favCount = store.savedWords(VocabularyStore.FAVORITES).size();
        binding.tvFavoritesCount.setVisibility(favCount > 0 ? View.VISIBLE : View.GONE);
        if (favCount > 0) {
            binding.tvFavoritesCount.setText(getString(R.string.study_favorites_count, favCount));
        }
    }
}
